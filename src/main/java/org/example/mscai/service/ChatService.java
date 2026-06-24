package org.example.mscai.service;

import org.example.mscai.entity.Message;
import org.example.mscai.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private final MessageRepository messageRepository;

    public ChatService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    /** 取某工单全部历史消息(按时间升序) */
    public List<Message> getHistory(Long ticketId) {
        return messageRepository.findByTicketIdOrderByCreatedAtAsc(ticketId);
    }

    /** 持久化一条消息 */
    @Transactional
    public Message save(Long ticketId, String from, String to, String content) {
        return save(ticketId, from, to, content, false, null, null, null);
    }

    /** 持久化一条消息(可标记为 AI 回复) */
    @Transactional
    public Message save(Long ticketId, String from, String to, String content, boolean isAi) {
        return save(ticketId, from, to, content, isAi, null, null, null);
    }

    /** 持久化一条消息(完整参数,含附件) */
    @Transactional
    public Message save(Long ticketId, String from, String to, String content, boolean isAi,
                        Long attachmentId, String attachmentUrl, String attachmentName) {
        Message m = new Message();
        m.setTicketId(ticketId);
        m.setFromUser(from);
        m.setToUser(to);
        m.setContent(content);
        m.setIsAi(isAi);
        m.setAttachmentId(attachmentId);
        m.setAttachmentUrl(attachmentUrl);
        m.setAttachmentName(attachmentName);
        return messageRepository.save(m);
    }

    /** 标记某用户在某工单的所有未读消息为已读,返回受影响行数 */
    @Transactional
    public int markAsRead(String username, Long ticketId) {
        return messageRepository.markAsReadByTicketId(username, ticketId);
    }

    /** 获取某用户在各工单的未读消息数 */
    public Map<Long, Long> getUnreadCountByUser(String username) {
        List<Object[]> rows = messageRepository.countUnreadGroupByTicket(username);
        return rows.stream().collect(Collectors.toMap(
                row -> (Long) row[0],
                row -> (Long) row[1]
        ));
    }

    /** 获取某用户在某工单的未读消息数 */
    public long getUnreadCount(String username, Long ticketId) {
        return messageRepository.countUnreadByTicketId(username, ticketId);
    }

    /** 撤回消息 */
    @Transactional
    public Message revoke(Long messageId, String username) {
        Message msg = messageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("消息不存在: " + messageId));
        if (!msg.getFromUser().equals(username)) {
            throw new RuntimeException("只能撤回自己发送的消息");
        }
        msg.setIsRevoked(true);
        msg.setContent("该消息已撤回");
        return messageRepository.save(msg);
    }
}
