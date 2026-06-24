package org.example.mscai.service;

import org.example.mscai.dto.AttachmentVO;
import org.example.mscai.entity.Attachment;
import org.example.mscai.entity.User;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.AttachmentRepository;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AttachmentService 单元测试")
class AttachmentServiceTest {

    @Mock private AttachmentRepository attachmentRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private AttachmentService attachmentService;

    @Nested
    @DisplayName("upload - 上传附件")
    class UploadTests {

        @Test
        @DisplayName("空文件抛异常")
        void upload_emptyFile() {
            MockMultipartFile emptyFile = new MockMultipartFile("file", "test.txt", "text/plain", new byte[0]);

            assertThatThrownBy(() -> attachmentService.upload(1L, emptyFile))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("文件不能为空");
        }

        @Test
        @DisplayName("用户不存在时抛异常")
        void upload_userNotFound() {
            MockMultipartFile file = new MockMultipartFile("file", "test.txt", "text/plain", "hello".getBytes());

            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("unknown");
                when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

                assertThatThrownBy(() -> attachmentService.upload(1L, file))
                        .isInstanceOf(BusinessException.class);
            }
        }
    }

    @Nested
    @DisplayName("getByTicketId - 获取附件列表")
    class GetByTicketIdTests {

        @Test
        @DisplayName("正常获取附件列表")
        void getByTicketId_success() {
            Attachment att = new Attachment();
            att.setId(1L);
            att.setTicketId(1L);
            att.setFileName("test.png");
            att.setUrl("/uploads/test.png");
            att.setFileSize(1024L);
            att.setUploadedAt(LocalDateTime.now());

            when(attachmentRepository.findByTicketIdOrderByUploadedAtDesc(1L)).thenReturn(List.of(att));

            List<AttachmentVO> result = attachmentService.getByTicketId(1L);

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getFileName()).isEqualTo("test.png");
        }

        @Test
        @DisplayName("无附件返回空列表")
        void getByTicketId_empty() {
            when(attachmentRepository.findByTicketIdOrderByUploadedAtDesc(999L)).thenReturn(List.of());

            List<AttachmentVO> result = attachmentService.getByTicketId(999L);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("delete - 删除附件")
    class DeleteTests {

        @Test
        @DisplayName("附件不存在时抛异常")
        void delete_notFound() {
            when(attachmentRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> attachmentService.delete(999L))
                    .isInstanceOf(BusinessException.class);
        }
    }
}
