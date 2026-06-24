package org.example.mscai.service;

import org.example.mscai.dto.AttachmentVO;
import org.example.mscai.entity.Attachment;
import org.example.mscai.entity.User;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.AttachmentRepository;
import org.example.mscai.repository.UserRepository;
import org.example.mscai.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

@Service
public class AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    public AttachmentService(AttachmentRepository attachmentRepository, UserRepository userRepository) {
        this.attachmentRepository = attachmentRepository;
        this.userRepository = userRepository;
    }

    /** 上传附件 */
    @Transactional
    public AttachmentVO upload(Long ticketId, MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException("文件不能为空");
        }

        String username = SecurityUtils.currentUsername();
        User uploader = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("当前用户不存在: " + username));

        try {
            // 确保上传目录存在
            Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(uploadPath);

            // 生成唯一文件名
            String originalName = file.getOriginalFilename();
            String ext = "";
            if (originalName != null && originalName.contains(".")) {
                ext = originalName.substring(originalName.lastIndexOf("."));
            }
            String storedName = UUID.randomUUID().toString() + ext;

            // 保存文件
            Path targetPath = uploadPath.resolve(storedName);
            file.transferTo(targetPath.toFile());

            // 持久化记录
            Attachment attachment = new Attachment();
            attachment.setTicketId(ticketId);
            attachment.setUploaderId(uploader.getId());
            attachment.setFileName(originalName);
            attachment.setUrl("/uploads/" + storedName);
            attachment.setFileSize(file.getSize());
            attachment.setContentType(file.getContentType());

            return AttachmentVO.from(attachmentRepository.save(attachment));
        } catch (IOException e) {
            throw new BusinessException("文件上传失败: " + e.getMessage());
        }
    }

    /** 获取工单附件列表 */
    public List<AttachmentVO> getByTicketId(Long ticketId) {
        return attachmentRepository.findByTicketIdOrderByUploadedAtDesc(ticketId)
                .stream().map(AttachmentVO::from).toList();
    }

    /** 删除附件 */
    @Transactional
    public void delete(Long id) {
        Attachment att = attachmentRepository.findById(id)
                .orElseThrow(() -> new BusinessException("附件不存在: " + id));
        // 删除文件
        try {
            Path filePath = Paths.get(uploadDir).toAbsolutePath().normalize()
                    .resolve(att.getUrl().replace("/uploads/", ""));
            Files.deleteIfExists(filePath);
        } catch (IOException ignored) {
            // 文件删除失败不影响数据库记录删除
        }
        attachmentRepository.deleteById(id);
    }
}
