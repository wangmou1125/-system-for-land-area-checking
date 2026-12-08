// 导入 land.geojson 并生成演示业务数据
const fs = require('fs');
const path = require('path');
const mysql = require('mysql2/promise');
const bcrypt = require('bcryptjs');

const GJ = 'D:/毕设/land.geojson';
const UPLOAD = path.resolve(__dirname, '../uploads');
const DB_PASSWORD = process.env.DB_PASSWORD || '';
const R = 6378137;

// 仅用于生成演示数据；运行时面积以后端 GeoUtil 为准，调整公式时需同步
function ringAreaMu(coords) {
  let s = 0;
  for (let i = 0; i < coords.length - 1; i++) {
    const [x1, y1] = coords[i];
    const [x2, y2] = coords[i + 1];
    s += ((x2 - x1) * Math.PI) / 180 * (2 + Math.sin((y1 * Math.PI) / 180) + Math.sin((y2 * Math.PI) / 180));
  }
  return Math.abs((s * R * R) / 2) / 666.6666667;
}
function center(coords) {
  let minx = 999, miny = 999, maxx = -999, maxy = -999;
  for (const [x, y] of coords) { minx = Math.min(minx, x); maxx = Math.max(maxx, x); miny = Math.min(miny, y); maxy = Math.max(maxy, y); }
  return [(minx + maxx) / 2, (miny + maxy) / 2];
}
const d = (n) => Math.round(n * 10000) / 10000;
const fmt = (dt) => dt.toISOString().slice(0, 19).replace('T', ' ');

(async () => {
  const db = await mysql.createConnection({ host: '127.0.0.1', user: 'root', password: DB_PASSWORD, database: 'land_check', charset: 'utf8mb4', multipleStatements: true });
  const gj = JSON.parse(fs.readFileSync(GJ, 'utf8'));
  const pwd = bcrypt.hashSync('123456', 10);

  // 行政区划
  const regions = [
    [0, '辽宁省', '210000', 1, 1],
    [1, '阜新市', '210900', 2, 1],
    [2, '阜新蒙古族自治县', '210921', 3, 1],
    [3, '太平镇', '210921101', 4, 1],
    [4, '太平村', '210921101201', 5, 1],
    [4, '新邱村', '210921101202', 5, 2],
    [4, '扣卜村', '210921101203', 5, 3],
    [4, '水泉村', '210921101204', 5, 4],
    [4, '管营子村', '210921101205', 5, 5],
  ];
  for (const r of regions) await db.query('INSERT INTO region(parent_id,region_name,region_code,level,sort) VALUES (?,?,?,?,?)', r);
  const [regionRows] = await db.query('SELECT * FROM region WHERE level=5');
  const villageMap = Object.fromEntries(regionRows.map(r => [r.region_name, r.id]));

  // 管理员 / 核查员账号
  const [adminUser] = await db.query("INSERT INTO sys_user(username,password,real_name,phone,role,email) VALUES ('admin',?,?,?,?,?)", [pwd, '赵建国', '13800000001', 'ADMIN', 'admin@land.gov.cn']);
  const adminId = adminUser.insertId;
  const inspectorSeed = [
    ['inspector01', '刘志强', '13800000011', '太平镇自然资源所', '所长'],
    ['inspector02', '王海燕', '13800000012', '阜蒙县确权办', '核查员'],
  ];
  const inspectorIds = [];
  for (const [u, name, phone, org, title] of inspectorSeed) {
    const [ur] = await db.query("INSERT INTO sys_user(username,password,real_name,phone,role) VALUES (?,?,?,?,'INSPECTOR')", [u, pwd, name, phone]);
    const [ir] = await db.query('INSERT INTO inspector(user_id,inspector_name,phone,org_name,job_title) VALUES (?,?,?,?,?)', [ur.insertId, name, phone, org, title]);
    inspectorIds.push(ir.insertId);
  }

  // 农户（geojson 中的 20 位权属人）
  const owners = [...new Set(gj.features.map(f => f.properties.owner_name))];
  const farmerMap = {};
  const farmerIdByName = {};
  const phoneByName = {};
  let fi = 1;
  for (const name of owners) {
    const phone = '139' + String(10000000 + fi).slice(0, 8);
    const username = 'farmer' + String(fi).padStart(2, '0');
    const group = gj.features.find(f => f.properties.owner_name === name).properties.village_group;
    const vname = ['太平村', '新邱村', '扣卜村', '水泉村', '管营子村'].find(v => group.startsWith(v)) || '太平村';
    const [ur] = await db.query("INSERT INTO sys_user(username,password,real_name,phone,role) VALUES (?,?,?,?,'FARMER')", [username, pwd, name, phone]);
    const [fr] = await db.query('INSERT INTO farmer(user_id,farmer_name,phone,village_group,region_id,address) VALUES (?,?,?,?,?,?)', [ur.insertId, name, phone, group, villageMap[vname], '辽宁省阜新市阜新蒙古族自治县太平镇' + group]);
    farmerMap[username] = fr.insertId;
    farmerIdByName[name] = fr.insertId;
    phoneByName[name] = phone;
    fi++;
  }

  // 地块
  const landTypeByVillage = {};
  const usedCodes = new Set();
  const plotIds = {};
  const insertPlot = async (f, measuredFactor, unmeasured) => {
    const p = f.properties;
    let code = p.plot_id;
    if (usedCodes.has(code)) { let n = 2; while (usedCodes.has(code + '-' + n)) n++; code = code + '-' + n; }
    usedCodes.add(code);
    const ring = f.geometry.coordinates[0];
    const area = d(ringAreaMu(ring));
    const [clng, clat] = center(ring);
    const group = p.village_group || '';
    const vname = ['太平村', '新邱村', '扣卜村', '水泉村', '管营子村'].find(v => group.startsWith(v)) || '太平村';
    const confirm = d(Number(p.confirm_area) || area);
    const measured = unmeasured ? null : d(area * measuredFactor);
    const diff = measured == null ? null : d(measured - confirm);
    const rate = measured == null || !confirm ? null : Math.round((diff / confirm) * 10000) / 100;
    const status = unmeasured ? 'UNMEASURED' : (Math.abs(rate || 0) > 3 ? 'ABNORMAL' : 'NORMAL');
    const farmerId = farmerIdByName[p.owner_name] || null;
    const [pr] = await db.query(
      `INSERT INTO plot(plot_code,region_id,village_group,farmer_id,owner_name,owner_phone,land_type,confirm_area,measured_area,diff_area,diff_rate,area_status,geom,center_lng,center_lat,address,remark)
       VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)`,
      [code, villageMap[vname], group, farmerId, p.owner_name, phoneByName[p.owner_name] || null, p.land_type, confirm, measured, diff, rate, status,
        JSON.stringify(f.geometry), clng, clat, '辽宁省阜新市阜新蒙古族自治县太平镇' + group, f.properties.fid + ' 号图斑']
    );
    plotIds[p.fid] = pr.insertId;
    for (let i = 0; i < ring.length; i++) {
      await db.query('INSERT INTO plot_vertex(plot_id,seq,lng,lat) VALUES (?,?,?,?)', [pr.insertId, i + 1, ring[i][0], ring[i][1]]);
    }
    return { id: pr.insertId, code, area, measured, confirm, diff, rate, status, owner: p.owner_name, group, farmerId };
  };

  const abnormalFids = [2, 9, 17, 31, 46];
  const unmeasuredFids = [12, 20, 40, 55, 60];
  const plots = [];
  for (const f of gj.features) {
    const fid = f.properties.fid;
    plots.push(await insertPlot(f, abnormalFids.includes(fid) ? 1.057 : 1, unmeasuredFids.includes(fid)));
  }
  const plotByFid = Object.fromEntries(gj.features.map((f, i) => [f.properties.fid, plots[i]]));

  // 导入批次
  const [batch] = await db.query("INSERT INTO area_check_batch(batch_code,batch_name,plot_count,abnormal_count,importer_id,import_time,remark) VALUES ('B20261015001','2026年秋季耕地地块坐标导入',?,?,?,?,?)",
    [plots.length, abnormalitiesCount(plots), adminId, '2026-10-15 09:30:00', '导入 land.geojson，共 ' + plots.length + ' 个地块']);

  // 核查任务与记录
  const doneFids = [1, 2, 7, 9, 15, 17, 31, 46];
  const conclusions = {
    1: '实地测量与确权登记面积一致，界址清楚，无异议。',
    2: '实测面积大于登记面积，存在约 5.7% 差异，建议按实测结果变更登记。',
    7: '地块四至清楚，面积吻合，核查通过。',
    9: '实测面积偏大，疑与相邻地块界线偏差有关，已标记异常。',
    15: '面积一致，权属材料齐全。',
    17: '实测面积超出容差范围，需农户确认后办理变更。',
    31: '实测面积与登记面积差异明显，转异常处理。',
    46: '实测面积偏大，建议复测后更新确权数据。',
  };
  const taskIds = [];
  let ti = 1;
  for (const fid of doneFids) {
    const p = plotByFid[fid];
    const inspectorId = inspectorIds[ti % 2];
    const date = `2026-${['09', '10', '10', '09', '10', '10', '11', '09'][ti - 1]}-${String(5 + ti).padStart(2, '0')}`;
    const [t] = await db.query(
      "INSERT INTO verify_task(task_code,task_name,plot_id,inspector_id,task_type,status,plan_date,finish_time,remark,create_time) VALUES (?,?,?,?,?,?,?,?,?,?)",
      [`TK2026${String(ti).padStart(4, '0')}`, `${p.code} 地块面积例行核查`, p.id, inspectorId, 'ROUTINE', 'DONE', date, date + ' 16:30:00', '按年度核查计划执行', date + ' 08:30:00']
    );
    taskIds.push(t.insertId);
    const ab = p.status === 'ABNORMAL' ? 1 : 0;
    await db.query(
      "INSERT INTO verify_record(task_id,plot_id,inspector_id,measured_area,confirm_area,diff_area,diff_rate,is_abnormal,conclusion,verify_date,create_time) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
      [t.insertId, p.id, inspectorId, p.measured, p.confirm, p.diff, p.rate, ab, conclusions[fid], date, date + ' 16:20:00']
    );
    await db.query("INSERT INTO verify_task_log(task_id,operator_id,action,content,create_time) VALUES (?,?,'创建任务',?,?)", [t.insertId, adminId, '管理员下达核查任务', date + ' 08:30:00']);
    await db.query("INSERT INTO verify_task_log(task_id,operator_id,action,content,create_time) VALUES (?,?,'完成核查',?,?)", [t.insertId, inspectorId, conclusions[fid], date + ' 16:30:00']);
    ti++;
  }
  // 待办任务
  const pendingFids = unmeasuredFids.slice(0, 4);
  for (const fid of pendingFids) {
    const p = plotByFid[fid];
    const inspectorId = inspectorIds[ti % 2];
    const [t] = await db.query(
      "INSERT INTO verify_task(task_code,task_name,plot_id,inspector_id,task_type,status,plan_date,remark,create_time) VALUES (?,?,?,?,?,?,?,?,?)",
      [`TK2026${String(ti).padStart(4, '0')}`, `${p.code} 地块面积核查`, p.id, inspectorId, 'ROUTINE', ti % 2 ? 'PENDING' : 'PROCESSING', '2026-11-' + String(12 + ti).padStart(2, '0'), '秋季专项核查待办', '2026-11-05 10:00:00']
    );
    await db.query("INSERT INTO verify_task_log(task_id,operator_id,action,content,create_time) VALUES (?,?,'创建任务',?,?)", [t.insertId, adminId, '管理员下达核查任务', '2026-11-05 10:00:00']);
    ti++;
  }

  // 异议工单
  const tickets = [
    ['周守田', 1, '地块东侧边界与实际不符', '我家 P001 地块东边实际到排水沟，系统中画的范围偏小，请核查。', 'PENDING', null, null, '2026-11-06 09:12:00'],
    ['张福生', 2, '实测面积与确权面积差异较大', '村里通知我地块面积复核结果比证书上多，想确认是否准确。', 'PROCESSING', inspectorIds[0], null, '2026-11-04 14:35:00'],
    ['李建', 3, '联系电话已变更', '原登记手机号已停用，现使用 13900001234，请协助更新。', 'DONE', inspectorIds[1], '已核实并在系统中更新农户联系电话。', '2026-10-28 10:20:00'],
    ['王桂兰', 7, '与相邻地块界线重叠', 'P007 与邻居地块在图上有一小段重叠，请安排实地测量。', 'PENDING', null, null, '2026-11-08 16:05:00'],
  ];
  let fbi = 1;
  for (const [owner, fid, title, content, status, handlerId, result, ct] of tickets) {
    const p = plotByFid[fid];
    const [t] = await db.query(
      "INSERT INTO feedback_ticket(ticket_code,plot_id,farmer_id,title,content,contact_phone,status,handler_id,handle_result,create_time,handle_time) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
      [`FB2026${String(fbi).padStart(4, '0')}`, p.id, p.farmerId, title, content, phoneByName[owner], status, handlerId, result, ct, result ? '2026-10-29 09:00:00' : null]
    );
    if (fbi === 2) {
      await db.query("INSERT INTO feedback_reply(ticket_id,user_id,user_name,content,create_time) VALUES (?,?,?,?,?)", [t.insertId, inspectorIds[0], '刘志强', '已收到反馈，正在调取该地块 2026 年测量成果，预计 3 个工作日内答复。', '2026-11-05 09:20:00']);
    }
    if (fbi === 3) {
      await db.query("INSERT INTO feedback_reply(ticket_id,user_id,user_name,content,create_time) VALUES (?,?,?,?,?)", [t.insertId, inspectorIds[1], '王海燕', '已电话联系农户确认新号码，系统信息已更新。', '2026-10-29 09:00:00']);
    }
    fbi++;
  }

  // 地块变更留痕
  const changeSeeds = [
    [plotByFid[2].id, 'AREA', '{"confirmArea":60.9,"measuredArea":60.9}', '{"confirmArea":64.4,"measuredArea":64.4}', '实测面积复核后申请变更登记面积', inspectorIds[0], '2026-10-18 11:20:00'],
    [plotByFid[7].id, 'OWNER', '{"ownerName":"王桂兰"}', '{"ownerName":"王桂兰","ownerPhone":"13900009999"}', '农户联系电话变更', inspectorIds[1], '2026-10-29 09:00:00'],
    [plotByFid[1].id, 'GEOM', '{"vertexCount":6}', '{"vertexCount":6,"remark":"东边界按实地排水沟修正"}', '界线与实地不符，按实测拐点修正', inspectorIds[0], '2026-11-02 15:40:00'],
  ];
  for (const c of changeSeeds) await db.query('INSERT INTO plot_change(plot_id,change_type,before_data,after_data,reason,operator_id,change_time) VALUES (?,?,?,?,?,?,?)', c);

  // 配置
  const configs = [
    ['area_diff_threshold', '面积差异容差(%)', '3', '实测面积与确权面积差异超过该比例标记为异常地块'],
    ['system_name', '系统名称', '农村耕地确权土地面积核查系统', '系统标题'],
    ['map_center', '地图默认中心', '121.1959,42.2733', '经度,纬度'],
    ['map_zoom', '地图默认级别', '15', 'Leaflet 缩放级别'],
    ['upload_max_size', '附件大小上限(MB)', '20', '单个附件大小限制'],
    ['import_area_unit', '面积单位', '亩', '系统统一使用亩'],
  ];
  for (const c of configs) await db.query('INSERT INTO sys_config(config_key,config_name,config_value,remark) VALUES (?,?,?,?)', c);

  // 公告
  const notices = [
    ['关于开展 2026 年秋季耕地确权面积核查的通知', '各村民小组：为做好耕地确权面积复核工作，即日起对太平镇范围内确权地块开展秋季核查，请各农户配合核查人员现场指界。', 'WORK', 1, '2026-10-08 09:00:00'],
    ['耕地确权面积差异处理办法（试行）', '实测面积与确权登记面积差异在 3% 以内的，视为一致；超过 3% 的，应查明原因并按程序办理变更登记。', 'POLICY', 1, '2026-09-20 10:00:00'],
    ['系统上线试运行公告', '农村耕地确权土地面积核查系统即日起上线试运行，农户可登录查看本人地块确权信息及历史核查记录。', 'NOTICE', 1, '2026-09-01 08:30:00'],
  ];
  for (const n of notices) await db.query('INSERT INTO notice(title,content,type,publisher_id,status,publish_time) VALUES (?,?,?,?,1,?)', [n[0], n[1], n[2], adminId, n[4]]);

  // 字典
  const [dt1] = await db.query("INSERT INTO dict_type(dict_code,dict_name,remark) VALUES ('land_type','地类','耕地地类')");
  const [dt2] = await db.query("INSERT INTO dict_type(dict_code,dict_name,remark) VALUES ('task_type','核查类型','核查任务类型')");
  const [dt3] = await db.query("INSERT INTO dict_type(dict_code,dict_name,remark) VALUES ('change_type','变更类型','地块变更类型')");
  for (const [l, v, s] of [['旱地', '旱地', 1], ['水浇地', '水浇地', 2], ['树地', '树地', 3]]) await db.query('INSERT INTO dict_item(dict_type_id,item_label,item_value,sort) VALUES (?,?,?,?)', [dt1.insertId, l, v, s]);
  for (const [l, v, s] of [['例行核查', 'ROUTINE', 1], ['异议核查', 'FEEDBACK', 2], ['变更核查', 'CHANGE', 3]]) await db.query('INSERT INTO dict_item(dict_type_id,item_label,item_value,sort) VALUES (?,?,?,?)', [dt2.insertId, l, v, s]);
  for (const [l, v, s] of [['面积变更', 'AREA', 1], ['权属变更', 'OWNER', 2], ['图形变更', 'GEOM', 3], ['其他', 'OTHER', 4]]) await db.query('INSERT INTO dict_item(dict_type_id,item_label,item_value,sort) VALUES (?,?,?,?)', [dt3.insertId, l, v, s]);

  // 示例附件
  const sampleDir = path.join(UPLOAD, 'sample');
  fs.mkdirSync(sampleDir, { recursive: true });
  const samples = [
    ['p001_权属来源证明.txt', 'P001 地块权属来源证明（演示材料）\n权属人：周守田\n面积：22.0 亩\n四至：东至排水沟，南至道路，西至张福生地，北至沟渠。\n太平镇人民政府 2026年'],
    ['p002_实测成果表.txt', 'P002 地块实测成果表（演示材料）\n权属人：张福生\n确权面积：60.9 亩\n实测面积：64.4 亩\n测量单位：阜蒙县确权办'],
    ['p007_承包合同扫描件.txt', 'P007 农村土地承包合同（演示材料）\n承包方：王桂兰\n发包方：太平村村民委员会\n承包面积：33.6 亩'],
  ];
  let atti = 0;
  for (const [name, content] of samples) {
    fs.writeFileSync(path.join(sampleDir, name), content, 'utf8');
    const plot = plotByFid[[1, 2, 7][atti]];
    const size = Buffer.byteLength(content, 'utf8');
    const rel = 'uploads/sample/' + name;
    await db.query('INSERT INTO plot_attachment(plot_id,file_name,original_name,file_type,file_path,file_size,uploader_id,remark) VALUES (?,?,?,?,?,?,?,?)',
      [plot.id, name, name, atti === 1 ? '实测成果' : '权属材料', rel, size, inspectorIds[atti % 2], '演示附件']);
    await db.query("INSERT INTO file_info(file_name,original_name,file_path,file_size,file_type,biz_type,biz_id,uploader_id) VALUES (?,?,?,?,?,?,?,?)",
      [name, name, rel, size, 'txt', 'PLOT', plot.id, inspectorIds[atti % 2]]);
    atti++;
  }

  // 操作日志
  const logSeeds = [
    [adminId, 'admin', '系统管理', '登录系统', 'POST', '127.0.0.1', '2026-11-09 08:30:12'],
    [adminId, 'admin', '地块管理', '导入地块坐标 land.geojson', 'POST', '127.0.0.1', '2026-10-15 09:30:00'],
    [adminId, 'admin', '用户管理', '新增核查人员账号 inspector02', 'POST', '127.0.0.1', '2026-10-10 10:15:00'],
    [1, 'inspector01', '核查任务', '完成 P002 地块核查', 'POST', '192.168.1.21', '2026-10-07 16:30:00'],
    [2, 'inspector02', '反馈工单', '处理农户李建联系电话变更工单', 'PUT', '192.168.1.22', '2026-10-29 09:00:00'],
    [3, 'farmer01', '异议反馈', '提交地块 P001 边界异议', 'POST', '192.168.1.35', '2026-11-06 09:12:00'],
  ];
  for (const l of logSeeds) await db.query('INSERT INTO sys_log(user_id,username,module,action,method,ip,create_time) VALUES (?,?,?,?,?,?,?)', l);

  const [cnt] = await db.query('SELECT COUNT(*) c FROM plot');
  console.log('seed done, plots =', cnt[0].c, 'batch =', batch.insertId);
  console.log('accounts: admin/123456, inspector01/123456, inspector02/123456, farmer01~farmer20/123456');
  await db.end();
})().catch(e => { console.error(e); process.exit(1); });

function abnormalitiesCount(plots) { return plots.filter(p => p.status === 'ABNORMAL').length; }
