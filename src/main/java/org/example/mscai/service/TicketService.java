package org.example.mscai.service;

import jakarta.persistence.criteria.Predicate;
import org.example.mscai.dto.CreateTicketRequest;
import org.example.mscai.dto.TicketDetailVO;
import org.example.mscai.dto.TicketVO;
import org.example.mscai.entity.Ticket;
import org.example.mscai.entity.TicketAssignment;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;
import org.example.mscai.entity.User;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.TicketAssignmentRepository;
import org.example.mscai.repository.TicketRepository;
import org.example.mscai.repository.UserRepository;
import org.example.mscai.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final AIService aiService;

    public TicketService(TicketRepository ticketRepository,
                         TicketAssignmentRepository assignmentRepository,
                         UserRepository userRepository, AIService aiService) {
        this.ticketRepository = ticketRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.aiService = aiService;
    }

    /** 新建工单 */
    @Transactional
    public TicketVO create(CreateTicketRequest req) {
        Ticket t = new Ticket();
        t.setTitle(req.getTitle());
        t.setDescription(req.getDescription());
        t.setPriority(req.getPriority() != null ? req.getPriority() : TicketPriority.MEDIUM);
        t.setStatus(TicketStatus.NEW);
        t.setAssigneeId(req.getAssigneeId());

        // 从 SecurityContext 取当前用户名,反查 user id 作为创建人
        String username = SecurityUtils.currentUsername();
        User creator = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("当前用户不存在: " + username));
        t.setCreatorId(creator.getId());

        Ticket saved = ticketRepository.save(t);

        // 异步调用 AI 自动分类(不阻塞创建流程)
        aiService.classifyTicket(saved.getId());

        return TicketVO.from(saved);
    }

    /** 条件分页查询 */
    public Page<TicketVO> pageQuery(TicketStatus status,
                                    TicketPriority priority,
                                    Long assigneeId,
                                    String keyword,
                                    LocalDateTime createdAfter,
                                    LocalDateTime createdBefore,
                                    Pageable pageable) {
        Specification<Ticket> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (assigneeId != null) {
                predicates.add(cb.equal(root.get("assigneeId"), assigneeId));
            }
            if (keyword != null && !keyword.isBlank()) {
                // 标题模糊匹配
                predicates.add(cb.like(root.get("title"), "%" + keyword.trim() + "%"));
            }
            if (createdAfter != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), createdAfter));
            }
            if (createdBefore != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), createdBefore));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return ticketRepository.findAll(spec, pageable).map(TicketVO::from);
    }

    /** 更新工单状态 */
    @Transactional
    public TicketVO updateStatus(Long id, TicketStatus newStatus) {
        Ticket t = ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException("工单不存在: " + id));

        // 简单状态机校验:CLOSED 不能再流转
        if (t.getStatus() == TicketStatus.CLOSED) {
            throw new BusinessException("工单已关闭,不可再修改状态");
        }
        t.setStatus(newStatus);
        // 触发 @PreUpdate,自动刷新 updatedAt
        return TicketVO.from(ticketRepository.save(t));
    }

    /**
     * 工单详情(不再单独调用 AI 生成建议)
     */
    public TicketDetailVO getDetail(Long id) {
        Ticket t = ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException("工单不存在: " + id));
        return TicketDetailVO.of(t);
    }

    /** 切换工单 AI 自动回复开关 */
    @Transactional
    public TicketVO toggleAiAutoReply(Long id, boolean enabled) {
        Ticket t = ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException("工单不存在: " + id));
        t.setAiAutoReply(enabled);
        return TicketVO.from(ticketRepository.save(t));
    }

    /** 硬删除工单(实际项目多用逻辑删除,这里演示用) */
    @Transactional
    public void delete(Long id) {
        if (!ticketRepository.existsById(id)) {
            throw new BusinessException("工单不存在: " + id);
        }
        ticketRepository.deleteById(id);
    }

    /** 分配工单给指定客服 */
    @Transactional
    public TicketVO assignTicket(Long ticketId, Long assigneeId) {
        Ticket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException("工单不存在: " + ticketId));
        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new BusinessException("用户不存在: " + assigneeId));

        // 记录分配历史
        String username = SecurityUtils.currentUsername();
        User assigner = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("当前用户不存在: " + username));

        TicketAssignment assignment = new TicketAssignment();
        assignment.setTicketId(ticketId);
        assignment.setAssigneeId(assigneeId);
        assignment.setAssignedBy(assigner.getId());
        assignmentRepository.save(assignment);

        // 更新工单处理人
        t.setAssigneeId(assigneeId);
        return TicketVO.from(ticketRepository.save(t));
    }
}
