package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.BizException;
import com.land.landcheck.common.JwtUtil;
import com.land.landcheck.common.LoginUser;
import com.land.landcheck.dto.LoginReq;
import com.land.landcheck.dto.PasswordReq;
import com.land.landcheck.dto.ProfileReq;
import com.land.landcheck.dto.UserSaveReq;
import com.land.landcheck.entity.Farmer;
import com.land.landcheck.entity.FeedbackTicket;
import com.land.landcheck.entity.Inspector;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.entity.SysUser;
import com.land.landcheck.entity.VerifyRecord;
import com.land.landcheck.entity.VerifyTask;
import com.land.landcheck.mapper.FarmerMapper;
import com.land.landcheck.mapper.FeedbackTicketMapper;
import com.land.landcheck.mapper.InspectorMapper;
import com.land.landcheck.mapper.PlotMapper;
import com.land.landcheck.mapper.SysUserMapper;
import com.land.landcheck.mapper.VerifyRecordMapper;
import com.land.landcheck.mapper.VerifyTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户与账号服务。
 *
 * <p>负责登录鉴权、个人资料、密码管理、用户分页，以及农户/核查员档案的联动维护。
 * 登录成功会更新最后登录时间并写入操作日志。</p>
 *
 * <p>注意：当前未实现登录失败次数限制与账号锁定，生产环境需补充。</p>
 */
@Service
@RequiredArgsConstructor
public class UserService {
    private final SysUserMapper userMapper;
    private final FarmerMapper farmerMapper;
    private final InspectorMapper inspectorMapper;
    private final PlotMapper plotMapper;
    private final FeedbackTicketMapper ticketMapper;
    private final VerifyTaskMapper taskMapper;
    private final VerifyRecordMapper recordMapper;
    private final BCryptPasswordEncoder encoder;
    private final JwtUtil jwtUtil;
    private final LogService logService;

    /**
     * 校验账号密码与启用状态，签发 JWT 并返回用户信息与角色档案 id。
     */
    public Map<String, Object> login(LoginReq req) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, req.getUsername()).last("limit 1"));
        if (user == null) throw new BizException("账号或密码错误");

        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            long minutes = Math.max(1, Duration.between(now, user.getLockedUntil()).toMinutes() + 1);
            throw new BizException("账号已锁定，请 " + minutes + " 分钟后再试");
        }

        if (!encoder.matches(req.getPassword(), user.getPassword())) {
            int attempts = (user.getFailedAttempts() == null ? 0 : user.getFailedAttempts()) + 1;
            user.setFailedAttempts(attempts);
            if (attempts >= 5) {
                user.setLockedUntil(now.plusMinutes(15));
                user.setFailedAttempts(0);
            }
            userMapper.updateById(user);
            throw new BizException("账号或密码错误");
        }

        if (user.getStatus() == null || user.getStatus() != 1) throw new BizException("账号已被禁用，请联系管理员");
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginTime(now);
        userMapper.updateById(user);

        LoginUser lu = buildLoginUser(user);
        AuthContext.set(lu);
        logService.record("系统登录", "登录系统", "POST", req.getUsername());
        AuthContext.clear();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", jwtUtil.createToken(user));
        data.put("user", safe(user, lu));
        return data;
    }

    /**
     * 退出登录：递增令牌版本，使当前令牌立即失效。
     */
    public void logout() {
        SysUser user = userMapper.selectById(AuthContext.userId());
        if (user != null) {
            user.setTokenVersion((user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1);
            userMapper.updateById(user);
        }
        logService.record("系统登录", "退出系统", "POST", null);
    }

    /**
     * 获取当前登录用户信息（不返回密码）。
     */
    public Map<String, Object> current() {
        SysUser user = userMapper.selectById(AuthContext.userId());
        if (user == null) throw new BizException(401, "账号不存在");
        LoginUser lu = new LoginUser();
        lu.setId(user.getId());
        lu.setUsername(user.getUsername());
        lu.setRealName(user.getRealName());
        lu.setRole(user.getRole());
        lu.setPhone(user.getPhone());
        if ("FARMER".equals(user.getRole())) {
            Farmer f = farmerMapper.selectOne(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, user.getId()).last("limit 1"));
            if (f != null) lu.setFarmerId(f.getId());
        } else if ("INSPECTOR".equals(user.getRole())) {
            Inspector i = inspectorMapper.selectOne(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, user.getId()).last("limit 1"));
            if (i != null) lu.setInspectorId(i.getId());
        }
        return safe(user, lu);
    }

    private LoginUser buildLoginUser(SysUser user) {
        LoginUser lu = new LoginUser();
        lu.setId(user.getId());
        lu.setUsername(user.getUsername());
        lu.setRealName(user.getRealName());
        lu.setRole(user.getRole());
        lu.setPhone(user.getPhone());
        if ("FARMER".equals(user.getRole())) {
            Farmer f = farmerMapper.selectOne(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, user.getId()).last("limit 1"));
            if (f != null) lu.setFarmerId(f.getId());
        } else if ("INSPECTOR".equals(user.getRole())) {
            Inspector i = inspectorMapper.selectOne(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, user.getId()).last("limit 1"));
            if (i != null) lu.setInspectorId(i.getId());
        }
        return lu;
    }

    private Map<String, Object> safe(SysUser user, LoginUser lu) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("username", user.getUsername());
        m.put("realName", user.getRealName());
        m.put("phone", user.getPhone());
        m.put("email", user.getEmail());
        m.put("role", user.getRole());
        m.put("avatar", user.getAvatar());
        m.put("status", user.getStatus());
        m.put("createTime", user.getCreateTime());
        m.put("farmerId", lu.getFarmerId());
        m.put("inspectorId", lu.getInspectorId());
        return m;
    }

    public void updateProfile(ProfileReq req) {
        SysUser user = userMapper.selectById(AuthContext.userId());
        if (user == null) throw new BizException("账号不存在");
        if (req.getRealName() != null && !req.getRealName().isBlank()) user.setRealName(req.getRealName());
        if (req.getPhone() != null) user.setPhone(req.getPhone());
        if (req.getEmail() != null) user.setEmail(req.getEmail());
        userMapper.updateById(user);
        if ("FARMER".equals(user.getRole())) {
            Farmer f = farmerMapper.selectOne(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, user.getId()).last("limit 1"));
            if (f != null) {
                f.setFarmerName(user.getRealName());
                f.setPhone(user.getPhone());
                farmerMapper.updateById(f);
                updatePlotOwnerPhone(f);
            }
        } else if ("INSPECTOR".equals(user.getRole())) {
            Inspector i = inspectorMapper.selectOne(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, user.getId()).last("limit 1"));
            if (i != null) {
                i.setInspectorName(user.getRealName());
                i.setPhone(user.getPhone());
                inspectorMapper.updateById(i);
            }
        }
        logService.record("个人中心", "修改个人资料", "PUT", null);
    }

    private void updatePlotOwnerPhone(Farmer f) {
        // 地块中冗余的权属人信息同步更新，保证地图悬停信息准确
        com.land.landcheck.entity.Plot update = new com.land.landcheck.entity.Plot();
        update.setOwnerName(f.getFarmerName());
        update.setOwnerPhone(f.getPhone());
        plotMapper.update(update, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<com.land.landcheck.entity.Plot>()
                .eq("farmer_id", f.getId()));
    }

    /**
     * 修改本人密码，需先校验原密码。
     */
    public void changePassword(PasswordReq req) {
        SysUser user = userMapper.selectById(AuthContext.userId());
        if (user == null) throw new BizException("账号不存在");
        if (!encoder.matches(req.getOldPassword(), user.getPassword())) throw new BizException("原密码不正确");
        user.setPassword(encoder.encode(req.getNewPassword()));
        user.setTokenVersion((user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1);
        userMapper.updateById(user);
        logService.record("个人中心", "修改登录密码", "PUT", null);
    }

    /**
     * 分页查询用户，返回前统一清空密码字段。
     */
    public Page<SysUser> page(int pageNum, int pageSize, String role, String keyword, Integer status) {
        LambdaQueryWrapper<SysUser> q = new LambdaQueryWrapper<>();
        if (role != null && !role.isBlank()) q.eq(SysUser::getRole, role);
        if (status != null) q.eq(SysUser::getStatus, status);
        if (keyword != null && !keyword.isBlank()) {
            q.and(w -> w.like(SysUser::getUsername, keyword).or().like(SysUser::getRealName, keyword).or().like(SysUser::getPhone, keyword));
        }
        q.orderByAsc(SysUser::getId);
        Page<SysUser> page = userMapper.selectPage(new Page<>(pageNum, pageSize), q);
        page.getRecords().forEach(u -> u.setPassword(null));
        return page;
    }

    public Map<String, Object> detail(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) throw new BizException("账号不存在");
        user.setPassword(null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("user", user);
        if ("FARMER".equals(user.getRole())) {
            m.put("farmer", farmerMapper.selectOne(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, id).last("limit 1")));
        } else if ("INSPECTOR".equals(user.getRole())) {
            m.put("inspector", inspectorMapper.selectOne(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, id).last("limit 1")));
        }
        return m;
    }

    /**
     * 新增用户并按角色同步创建农户/核查员档案。
     */
    @Transactional
    public SysUser create(UserSaveReq req) {
        if (req.getUsername() == null || req.getUsername().isBlank()) throw new BizException("请填写登录账号");
        if (req.getPassword() == null || req.getPassword().length() < 6) throw new BizException("密码至少 6 位");
        if (req.getRole() == null || !List.of("ADMIN", "INSPECTOR", "FARMER").contains(req.getRole())) throw new BizException("请选择正确的用户角色");
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, req.getUsername())) > 0)
            throw new BizException("登录账号已存在");

        SysUser user = new SysUser();
        user.setUsername(req.getUsername());
        user.setPassword(encoder.encode(req.getPassword()));
        user.setRealName(req.getRealName());
        user.setPhone(req.getPhone());
        user.setEmail(req.getEmail());
        user.setRole(req.getRole());
        user.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        userMapper.insert(user);
        saveArchive(user, req);
        logService.record("用户管理", "新增" + roleLabel(req.getRole()) + " " + req.getUsername(), "POST", null);
        user.setPassword(null);
        return user;
    }

    /**
     * 更新用户基础信息并同步档案。
     */
    @Transactional
    public void update(Long id, UserSaveReq req) {
        SysUser user = userMapper.selectById(id);
        if (user == null) throw new BizException("账号不存在");
        if (req.getRealName() != null) user.setRealName(req.getRealName());
        if (req.getPhone() != null) user.setPhone(req.getPhone());
        if (req.getEmail() != null) user.setEmail(req.getEmail());
        if (req.getStatus() != null) user.setStatus(req.getStatus());
        userMapper.updateById(user);
        saveArchive(user, req);
        logService.record("用户管理", "编辑账号 " + user.getUsername(), "PUT", null);
    }

    private void saveArchive(SysUser user, UserSaveReq req) {
        if ("FARMER".equals(user.getRole())) {
            Farmer f = farmerMapper.selectOne(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, user.getId()).last("limit 1"));
            if (f == null) {
                f = new Farmer();
                f.setUserId(user.getId());
            }
            f.setFarmerName(user.getRealName());
            f.setPhone(user.getPhone());
            f.setIdCard(req.getIdCard());
            f.setGender(req.getGender());
            f.setVillageGroup(req.getVillageGroup());
            f.setRegionId(req.getRegionId());
            f.setAddress(req.getAddress());
            f.setStatus(user.getStatus());
            if (f.getId() == null) farmerMapper.insert(f); else farmerMapper.updateById(f);
        } else if ("INSPECTOR".equals(user.getRole())) {
            Inspector i = inspectorMapper.selectOne(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, user.getId()).last("limit 1"));
            if (i == null) {
                i = new Inspector();
                i.setUserId(user.getId());
            }
            i.setInspectorName(user.getRealName());
            i.setPhone(user.getPhone());
            i.setOrgName(req.getOrgName());
            i.setJobTitle(req.getJobTitle());
            i.setStatus(user.getStatus());
            if (i.getId() == null) inspectorMapper.insert(i); else inspectorMapper.updateById(i);
        }
    }

    /**
     * 管理员重置密码为默认值 123456。
     */
    public void resetPassword(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) throw new BizException("账号不存在");
        user.setPassword(encoder.encode("123456"));
        user.setTokenVersion((user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1);
        userMapper.updateById(user);
        logService.record("用户管理", "重置账号密码 " + user.getUsername(), "PUT", null);
    }

    /**
     * 启用或禁用账号，禁止禁用当前登录账号。
     */
    public void toggleStatus(Long id, Integer status) {
        SysUser user = userMapper.selectById(id);
        if (user == null) throw new BizException("账号不存在");
        if (user.getId().equals(AuthContext.userId()) && status != null && status == 0) throw new BizException("不能禁用当前登录账号");
        user.setStatus(status);
        if (status != null && status == 0) {
            user.setTokenVersion((user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1);
        }
        userMapper.updateById(user);
        logService.record("用户管理", (status != null && status == 1 ? "启用" : "禁用") + "账号 " + user.getUsername(), "PUT", null);
    }

    /**
     * 删除用户。
     *
     * <p>删除前会检查关联业务数据，避免产生孤儿记录：</p>
     * <ul>
     *   <li>农户：名下存在地块或异议工单时禁止删除；</li>
     *   <li>核查员：名下存在核查任务或核查记录时禁止删除。</li>
     * </ul>
     *
     * <p>同时禁止删除当前登录账号，且系统至少保留一个管理员。</p>
     */
    @Transactional
    public void delete(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) throw new BizException("账号不存在");
        if (user.getId().equals(AuthContext.userId())) throw new BizException("不能删除当前登录账号");
        if ("ADMIN".equals(user.getRole()) && userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getRole, "ADMIN")) <= 1)
            throw new BizException("系统至少需要保留一个管理员账号");

        if ("FARMER".equals(user.getRole())) {
            Farmer farmer = farmerMapper.selectOne(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, id).last("limit 1"));
            if (farmer != null) {
                long plotCount = plotMapper.selectCount(new LambdaQueryWrapper<Plot>().eq(Plot::getFarmerId, farmer.getId()));
                long ticketCount = ticketMapper.selectCount(new LambdaQueryWrapper<FeedbackTicket>().eq(FeedbackTicket::getFarmerId, farmer.getId()));
                if (plotCount > 0 || ticketCount > 0) {
                    throw new BizException("该农户名下还有 " + plotCount + " 个地块、" + ticketCount + " 条异议工单，请先转移或处理后再删除账号");
                }
            }
            farmerMapper.delete(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, id));
        }

        if ("INSPECTOR".equals(user.getRole())) {
            Inspector inspector = inspectorMapper.selectOne(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, id).last("limit 1"));
            if (inspector != null) {
                long taskCount = taskMapper.selectCount(new LambdaQueryWrapper<VerifyTask>().eq(VerifyTask::getInspectorId, inspector.getId()));
                long recordCount = recordMapper.selectCount(new LambdaQueryWrapper<VerifyRecord>().eq(VerifyRecord::getInspectorId, inspector.getId()));
                if (taskCount > 0 || recordCount > 0) {
                    throw new BizException("该核查员名下还有 " + taskCount + " 个核查任务、" + recordCount + " 条核查记录，请先转移后再删除账号");
                }
            }
            inspectorMapper.delete(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, id));
        }

        userMapper.deleteById(id);
        logService.record("用户管理", "删除账号 " + user.getUsername(), "DELETE", null);
    }

    public List<Farmer> farmers() {
        return farmerMapper.selectList(new LambdaQueryWrapper<Farmer>().orderByAsc(Farmer::getId));
    }

    public List<Inspector> inspectors() {
        return inspectorMapper.selectList(new LambdaQueryWrapper<Inspector>().orderByAsc(Inspector::getId));
    }

    private String roleLabel(String role) {
        return switch (role) {
            case "ADMIN" -> "管理员";
            case "INSPECTOR" -> "核查人员";
            case "FARMER" -> "农户";
            default -> role;
        };
    }
}
