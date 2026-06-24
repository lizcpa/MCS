package org.example.mscai.service;

import org.example.mscai.dto.CommentVO;
import org.example.mscai.dto.CreateCommentRequest;
import org.example.mscai.entity.Comment;
import org.example.mscai.entity.CommentType;
import org.example.mscai.entity.User;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.CommentRepository;
import org.example.mscai.repository.UserRepository;
import org.example.mscai.security.SecurityUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CommentService 单元测试")
class CommentServiceTest {

    @Mock private CommentRepository commentRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private CommentService commentService;

    @Nested
    @DisplayName("addComment - 添加评论")
    class AddCommentTests {

        @Test
        @DisplayName("添加内部评论")
        void addComment_internal() {
            CreateCommentRequest req = new CreateCommentRequest();
            req.setContent("这是内部备注");
            req.setType(CommentType.INTERNAL);

            User author = new User();
            author.setId(1L);
            author.setUsername("admin");

            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("admin");
                when(userRepository.findByUsername("admin")).thenReturn(Optional.of(author));
                when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
                    Comment c = inv.getArgument(0);
                    c.setId(1L);
                    return c;
                });

                CommentVO vo = commentService.addComment(1L, req);

                assertThat(vo.getContent()).isEqualTo("这是内部备注");
                assertThat(vo.getType()).isEqualTo(CommentType.INTERNAL);
                assertThat(vo.getAuthorName()).isEqualTo("admin");
            }
        }

        @Test
        @DisplayName("添加公开评论")
        void addComment_public() {
            CreateCommentRequest req = new CreateCommentRequest();
            req.setContent("公开回复");
            req.setType(CommentType.PUBLIC);

            User author = new User();
            author.setId(2L);
            author.setUsername("agent");

            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("agent");
                when(userRepository.findByUsername("agent")).thenReturn(Optional.of(author));
                when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
                    Comment c = inv.getArgument(0);
                    c.setId(2L);
                    return c;
                });

                CommentVO vo = commentService.addComment(1L, req);

                assertThat(vo.getType()).isEqualTo(CommentType.PUBLIC);
            }
        }

        @Test
        @DisplayName("用户不存在时抛异常")
        void addComment_userNotFound() {
            CreateCommentRequest req = new CreateCommentRequest();
            req.setContent("测试");

            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("unknown");
                when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

                assertThatThrownBy(() -> commentService.addComment(1L, req))
                        .isInstanceOf(BusinessException.class);
            }
        }
    }

    @Nested
    @DisplayName("getComments - 获取评论列表")
    class GetCommentsTests {

        @Test
        @DisplayName("正常获取评论列表")
        void getComments_success() {
            Comment c1 = new Comment();
            c1.setId(1L);
            c1.setTicketId(1L);
            c1.setAuthorId(1L);
            c1.setAuthorName("admin");
            c1.setContent("内部备注");
            c1.setType(CommentType.INTERNAL);
            c1.setCreatedAt(LocalDateTime.now());

            when(commentRepository.findByTicketIdOrderByCreatedAtAsc(1L)).thenReturn(List.of(c1));

            List<CommentVO> result = commentService.getComments(1L);

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getAuthorName()).isEqualTo("admin");
        }

        @Test
        @DisplayName("无评论返回空列表")
        void getComments_empty() {
            when(commentRepository.findByTicketIdOrderByCreatedAtAsc(999L)).thenReturn(List.of());

            List<CommentVO> result = commentService.getComments(999L);

            assertThat(result).isEmpty();
        }
    }
}
