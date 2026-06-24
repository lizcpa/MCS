package org.example.mscai.controller;

import jakarta.validation.Valid;
import org.example.mscai.annotation.Log;
import org.example.mscai.dto.*;
import org.example.mscai.entity.Message;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;
import org.example.mscai.service.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final ChatService chatService;
    private final CommentService commentService;
    private final TagService tagService;
    private final AttachmentService attachmentService;

    public TicketController(TicketService ticketService,
                            ChatService chatService,
                            CommentService commentService,
                            TagService tagService,
                            AttachmentService attachmentService) {
        this.ticketService = ticketService;
        this.chatService = chatService;
        this.commentService = commentService;
        this.tagService = tagService;
        this.attachmentService = attachmentService;
    }

    /** 新建工单 */
    @Log(action = "CREATE", description = "新建工单")
    @PostMapping
    public ResponseEntity<TicketVO> create(@Valid @RequestBody CreateTicketRequest req) {
        return ResponseEntity.ok(ticketService.create(req));
    }

    /** 分页查询 */
    @GetMapping
    public ResponseEntity<Page<TicketVO>> pageQuery(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime createdAfter,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime createdBefore,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(ticketService.pageQuery(
                status, priority, assigneeId, keyword, createdAfter, createdBefore, pageable));
    }

    /** 修改工单状态 */
    @Log(action = "UPDATE_STATUS", description = "更新工单状态")
    @PutMapping("/{id}/status")
    public ResponseEntity<TicketVO> updateStatus(@PathVariable Long id,
                                                 @Valid @RequestBody UpdateStatusRequest req) {
        return ResponseEntity.ok(ticketService.updateStatus(id, req.getStatus()));
    }

    /** 工单详情 */
    @GetMapping("/{id}")
    public ResponseEntity<TicketDetailVO> getDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ticketService.getDetail(id));
    }

    /** 切换工单 AI 自动回复开关 */
    @Log(action = "UPDATE_STATUS", description = "切换AI自动回复")
    @PutMapping("/{id}/ai-auto-reply")
    public ResponseEntity<TicketVO> toggleAiAutoReply(
            @PathVariable Long id,
            @RequestParam boolean enabled) {
        return ResponseEntity.ok(ticketService.toggleAiAutoReply(id, enabled));
    }

    /** 分配工单 */
    @Log(action = "UPDATE_STATUS", description = "分配工单")
    @PutMapping("/{id}/assign")
    public ResponseEntity<TicketVO> assignTicket(
            @PathVariable Long id,
            @RequestParam Long assigneeId) {
        return ResponseEntity.ok(ticketService.assignTicket(id, assigneeId));
    }

    /** 删除工单 */
    @Log(action = "DELETE", description = "删除工单")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        ticketService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ===== 评论 =====

    /** 添加评论 */
    @Log(action = "CREATE", description = "添加评论")
    @PostMapping("/{id}/comments")
    public ResponseEntity<CommentVO> addComment(
            @PathVariable Long id,
            @Valid @RequestBody CreateCommentRequest req) {
        return ResponseEntity.ok(commentService.addComment(id, req));
    }

    /** 获取评论列表 */
    @GetMapping("/{id}/comments")
    public ResponseEntity<List<CommentVO>> getComments(@PathVariable Long id) {
        return ResponseEntity.ok(commentService.getComments(id));
    }

    // ===== 标签 =====

    /** 更新工单标签 */
    @Log(action = "UPDATE", description = "更新工单标签")
    @PutMapping("/{id}/tags")
    public ResponseEntity<List<TagVO>> updateTags(
            @PathVariable Long id,
            @RequestBody List<String> tagNames) {
        return ResponseEntity.ok(tagService.updateTicketTags(id, tagNames));
    }

    /** 获取所有标签 */
    @GetMapping("/tags")
    public ResponseEntity<List<TagVO>> listAllTags() {
        return ResponseEntity.ok(tagService.listAll());
    }

    // ===== 附件 =====

    /** 上传附件 */
    @Log(action = "CREATE", description = "上传附件")
    @PostMapping("/{id}/attachments")
    public ResponseEntity<AttachmentVO> uploadAttachment(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(attachmentService.upload(id, file));
    }

    /** 获取附件列表 */
    @GetMapping("/{id}/attachments")
    public ResponseEntity<List<AttachmentVO>> getAttachments(@PathVariable Long id) {
        return ResponseEntity.ok(attachmentService.getByTicketId(id));
    }

    /** 删除附件 */
    @Log(action = "DELETE", description = "删除附件")
    @DeleteMapping("/attachments/{attachmentId}")
    public ResponseEntity<Void> deleteAttachment(@PathVariable Long attachmentId) {
        attachmentService.delete(attachmentId);
        return ResponseEntity.noContent().build();
    }

    // ===== 聊天历史 =====

    /** 拉取工单的全部聊天历史 */
    @GetMapping("/{id}/messages")
    public ResponseEntity<List<Message>> getMessages(@PathVariable Long id) {
        return ResponseEntity.ok(chatService.getHistory(id));
    }
}
