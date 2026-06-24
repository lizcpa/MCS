package org.example.mscai.service;

import org.example.mscai.dto.CommentVO;
import org.example.mscai.dto.CreateCommentRequest;
import org.example.mscai.entity.Comment;
import org.example.mscai.entity.User;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.CommentRepository;
import org.example.mscai.repository.UserRepository;
import org.example.mscai.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final UserRepository userRepository;

    public CommentService(CommentRepository commentRepository, UserRepository userRepository) {
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
    }

    /** 添加评论 */
    @Transactional
    public CommentVO addComment(Long ticketId, CreateCommentRequest req) {
        String username = SecurityUtils.currentUsername();
        User author = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("当前用户不存在: " + username));

        Comment comment = new Comment();
        comment.setTicketId(ticketId);
        comment.setAuthorId(author.getId());
        comment.setAuthorName(author.getUsername());
        comment.setContent(req.getContent());
        comment.setType(req.getType() != null ? req.getType() : org.example.mscai.entity.CommentType.INTERNAL);
        return CommentVO.from(commentRepository.save(comment));
    }

    /** 获取工单的评论列表 */
    public List<CommentVO> getComments(Long ticketId) {
        return commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId)
                .stream().map(CommentVO::from).toList();
    }
}
