package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.BizException;
import com.land.landcheck.common.LoginUser;
import com.land.landcheck.dto.FeedbackReq;
import com.land.landcheck.dto.HandleReq;
import com.land.landcheck.entity.*;
import com.land.landcheck.mapper.*;
import com.land.landcheck.util.CodeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 异议反馈服务。
 *
 * <p>农户对本人名下地块提交异议工单，核查员/管理员回复并办结；
 * 状态流转：PENDING 待处理 → PROCESSING 处理中 → DONE 已完成 / REJECTED 已驳回。
 * 农户只能查看和提交自己的工单，越权访问返回 403。</p>
 */
@Service
@RequiredArgsConstructor
public class FeedbackService {
    private final FeedbackTicketMapper ticketMapper;
    private final FeedbackReplyMapper replyMapper;
    private final PlotMapper plotMapper;
    private final FarmerMapper farmerMapper;
    private final SysUserMapper userMapper;
    private final LogService logService;

    /**
     * 农户提交异议工单，校验地块归属并生成工单编号。
     */
    @Transactional
    public FeedbackTicket create(FeedbackReq req) {
        LoginUser user = AuthContext.require();
        if (!"FARMER".equals(user.getRole())) throw new BizException("仅农户可提交异议反馈");
        if (req.getPlotId() == null) throw new BizException("请选择反馈地块");
        Plot plot = plotMapper.selectById(req.getPlotId());
        if (plot == null) throw new BizException("地块不存在");
        if (!Objects.equals(plot.getFarmerId(), user.getFarmerId())) throw new BizException(403, "只能对本人名下地块提交反馈");
        if (req.getTitle() == null || req.getTitle().isBlank()) throw new BizException("请填写反馈标题");

        FeedbackTicket ticket = new FeedbackTicket();
        ticket.setTicketCode(CodeUtil.next("FB"));
        ticket.setPlotId(plot.getId());
        ticket.setFarmerId(user.getFarmerId());
        ticket.setTitle(req.getTitle());
        ticket.setContent(req.getContent());
        ticket.setContactPhone(req.getContactPhone() == null || req.getContactPhone().isBlank() ? user.getPhone() : req.getContactPhone());
        ticket.setImages(req.getImages() == null || req.getImages().isEmpty() ? null : String.join(",", req.getImages()));
        ticket.setStatus("PENDING");
        ticket.setCreateTime(LocalDateTime.now());
        ticketMapper.insert(ticket);
        logService.record("异议反馈", "提交反馈工单 " + ticket.getTicketCode(), "POST", req.getTitle());
        return ticket;
    }

    /**
     * 分页查询工单：农户只看本人，管理端可按状态与关键字筛选。
     */
    public Page<Map<String, Object>> page(int pageNum, int pageSize, String status, String keyword) {
        LambdaQueryWrapper<FeedbackTicket> q = new LambdaQueryWrapper<>();
        LoginUser user = AuthContext.require();
        if ("FARMER".equals(user.getRole())) q.eq(FeedbackTicket::getFarmerId, user.getFarmerId());
        if (status != null && !status.isBlank()) q.eq(FeedbackTicket::getStatus, status);
        if (keyword != null && !keyword.isBlank()) {
            q.and(w -> w.like(FeedbackTicket::getTitle, keyword).or().like(FeedbackTicket::getTicketCode, keyword));
        }
        q.orderByDesc(FeedbackTicket::getId);
        Page<FeedbackTicket> page = ticketMapper.selectPage(new Page<>(pageNum, pageSize), q);
        Map<Long, Plot> plots = new HashMap<>();
        Map<Long, Farmer> farmers = new HashMap<>();
        Map<Long, SysUser> handlers = new HashMap<>();
        if (!page.getRecords().isEmpty()) {
            Set<Long> pids = new HashSet<>(), fids = new HashSet<>(), hids = new HashSet<>();
            page.getRecords().forEach(t -> {
                pids.add(t.getPlotId());
                if (t.getFarmerId() != null) fids.add(t.getFarmerId());
                if (t.getHandlerId() != null) hids.add(t.getHandlerId());
            });
            plotMapper.selectBatchIds(pids).forEach(p -> plots.put(p.getId(), p));
            if (!fids.isEmpty()) farmerMapper.selectBatchIds(fids).forEach(f -> farmers.put(f.getId(), f));
            if (!hids.isEmpty()) userMapper.selectBatchIds(hids).forEach(u -> handlers.put(u.getId(), u));
        }
        // 一次查询所有工单的回复数，避免逐条 count
        Map<Long, Long> replyCounts = new HashMap<>();
        if (!page.getRecords().isEmpty()) {
            List<Long> ticketIds = page.getRecords().stream().map(FeedbackTicket::getId).toList();
            for (Map<String, Object> row : replyMapper.selectMaps(new QueryWrapper<FeedbackReply>()
                    .select("ticket_id AS ticketId", "COUNT(*) AS cnt")
                    .in("ticket_id", ticketIds)
                    .groupBy("ticket_id"))) {
                Object idValue = row.containsKey("ticketId") ? row.get("ticketId") : row.get("ticket_id");
                Object countValue = row.containsKey("cnt") ? row.get("cnt") : row.get("CNT");
                if (idValue instanceof Number && countValue instanceof Number) {
                    replyCounts.put(((Number) idValue).longValue(), ((Number) countValue).longValue());
                }
            }
        }

        Page<Map<String, Object>> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ticket", t);
            Plot p = plots.get(t.getPlotId());
            m.put("plotCode", p == null ? "" : p.getPlotCode());
            m.put("ownerName", p == null ? "" : p.getOwnerName());
            m.put("villageGroup", p == null ? "" : p.getVillageGroup());
            Farmer f = farmers.get(t.getFarmerId());
            m.put("farmerName", f == null ? "" : f.getFarmerName());
            SysUser h = handlers.get(t.getHandlerId());
            m.put("handlerName", h == null ? "" : h.getRealName());
            m.put("replyCount", replyCounts.getOrDefault(t.getId(), 0L));
            return m;
        }).toList());
        return result;
    }

    /**
     * 工单详情：工单、地块、农户、处理人及全部回复。
     */
    public Map<String, Object> detail(Long id) {
        FeedbackTicket ticket = ticketMapper.selectById(id);
        if (ticket == null) throw new BizException("工单不存在");
        LoginUser user = AuthContext.require();
        if ("FARMER".equals(user.getRole()) && !Objects.equals(ticket.getFarmerId(), user.getFarmerId()))
            throw new BizException(403, "无权查看该工单");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ticket", ticket);
        m.put("plot", plotMapper.selectById(ticket.getPlotId()));
        m.put("farmer", ticket.getFarmerId() == null ? null : farmerMapper.selectById(ticket.getFarmerId()));
        m.put("handler", ticket.getHandlerId() == null ? null : userMapper.selectById(ticket.getHandlerId()));
        m.put("replies", replyMapper.selectList(new LambdaQueryWrapper<FeedbackReply>().eq(FeedbackReply::getTicketId, id).orderByAsc(FeedbackReply::getId)));
        return m;
    }

    /**
     * 工作人员回复工单，自动置为处理中并记录处理人。
     */
    @Transactional
    public FeedbackReply reply(Long ticketId, String content) {
        if (content == null || content.isBlank()) throw new BizException("请填写回复内容");
        LoginUser user = AuthContext.require();
        if ("FARMER".equals(user.getRole())) throw new BizException(403, "农户无权回复工单");
        FeedbackTicket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) throw new BizException("工单不存在");
        if ("DONE".equals(ticket.getStatus()) || "REJECTED".equals(ticket.getStatus())) throw new BizException("工单已办结，不能继续回复");
        FeedbackReply reply = new FeedbackReply();
        reply.setTicketId(ticketId);
        reply.setUserId(user.getId());
        reply.setUserName(user.getRealName());
        reply.setContent(content);
        replyMapper.insert(reply);
        ticket.setStatus("PROCESSING");
        ticket.setHandlerId(user.getId());
        ticketMapper.updateById(ticket);
        logService.record("反馈工单", "回复工单 " + ticket.getTicketCode(), "POST", content);
        return reply;
    }

    /**
     * 办结工单：需给出 DONE/REJECTED 与处理结果。
     */
    @Transactional
    public void handle(Long ticketId, HandleReq req) {
        LoginUser user = AuthContext.require();
        if ("FARMER".equals(user.getRole())) throw new BizException(403, "农户无权处理工单");
        FeedbackTicket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) throw new BizException("工单不存在");
        String status = req.getStatus();
        if (!List.of("DONE", "REJECTED").contains(status)) throw new BizException("请选择办结方式");
        if (req.getResult() == null || req.getResult().isBlank()) throw new BizException("请填写处理结果");
        ticket.setStatus(status);
        ticket.setHandlerId(user.getId());
        ticket.setHandleResult(req.getResult());
        ticket.setHandleTime(LocalDateTime.now());
        ticketMapper.updateById(ticket);

        FeedbackReply reply = new FeedbackReply();
        reply.setTicketId(ticketId);
        reply.setUserId(user.getId());
        reply.setUserName(user.getRealName());
        reply.setContent("【" + ("DONE".equals(status) ? "已办结" : "已驳回") + "】" + req.getResult());
        replyMapper.insert(reply);
        logService.record("反馈工单", ("DONE".equals(status) ? "办结" : "驳回") + "工单 " + ticket.getTicketCode(), "PUT", req.getResult());
    }
}
