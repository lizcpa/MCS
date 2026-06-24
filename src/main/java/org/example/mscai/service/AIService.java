package org.example.mscai.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.mscai.dto.ChatMessage;
import org.example.mscai.entity.Message;
import org.example.mscai.entity.Tag;
import org.example.mscai.entity.Ticket;
import org.example.mscai.repository.TagRepository;
import org.example.mscai.repository.TicketRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 自动回复服务。
 * 兼容:OpenAI 官方 / 小米 MiMo / 阿里云百炼 / DeepSeek
 * 切换服务商:改 application.yml 的 ai.base-url / ai.model 即可,代码不动。
 */
@Service
public class AIService {

    private static final String SYSTEM_PROMPT =
            "你是一名专业的客服助手,负责直接回复用户的问题。"
                    + "要求:语气礼貌、专业,先共情再给方案,中文回答,不超过 150 字。";

    private static final String CLASSIFY_PROMPT =
            "你是一个工单分类助手。根据工单的标题和描述,输出最相关的分类标签。"
                    + "要求:只输出标签名,用逗号分隔,不要输出其他内容。"
                    + "可选标签:退款咨询,技术故障,账户问题,功能建议,投诉,物流查询,其他。"
                    + "最多输出3个标签。";

    /** AI 系统用户名(用于标识 AI 发送的消息) */
    public static final String AI_USER = "AI-Assistant";

    @Value("${ai.api-key}")
    private String apiKey;

    @Value("${ai.base-url}")
    private String baseUrl;

    @Value("${ai.model}")
    private String model;

    private final RestClient restClient;
    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;
    private final TicketRepository ticketRepository;
    private final TagRepository tagRepository;

    public AIService(RestClient.Builder builder, ChatService chatService,
                     SimpMessagingTemplate messagingTemplate,
                     TicketRepository ticketRepository, TagRepository tagRepository) {
        this.restClient = builder.build();
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
        this.ticketRepository = ticketRepository;
        this.tagRepository = tagRepository;
    }

    /**
     * 根据用户问题生成建议回复话术(保留兼容,仅供内部调用)
     */
    public String generateReply(String userQuestion) {
        if (userQuestion == null || userQuestion.isBlank()) {
            return "(用户问题为空,无法生成建议)";
        }

        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", SYSTEM_PROMPT),
                        Map.of("role", "user", "content", userQuestion)
                ),
                "temperature", 0.7
        );

        ChatResponse resp = restClient.post()
                .uri(baseUrl + "/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(ChatResponse.class);

        if (resp == null || resp.choices == null || resp.choices.isEmpty()) {
            return "(AI 返回为空)";
        }
        return resp.choices.get(0).message.content;
    }

    /**
     * AI 自动回复并直接发送给客户。
     */
    @Async
    public void autoReplyAndSend(Long ticketId, String ticketTitle, String ticketDesc,
                                  String customerUser, List<Message> recentHistory) {
        try {
            List<Map<String, String>> messages = buildContextMessages(ticketTitle, ticketDesc, recentHistory);

            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", messages,
                    "temperature", 0.7
            );

            ChatResponse resp = restClient.post()
                    .uri(baseUrl + "/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(ChatResponse.class);

            if (resp == null || resp.choices == null || resp.choices.isEmpty()) {
                return;
            }

            String aiContent = resp.choices.get(0).message.content;
            sendAiMessage(ticketId, customerUser, aiContent);

        } catch (Exception e) {
            System.err.println("[AI自动回复失败] ticketId=" + ticketId + ", error=" + e.getMessage());
        }
    }

    /**
     * 流式 AI 回复:逐字推送给客户端(打字机效果)。
     * 使用 OpenAI 兼容的 stream=true 接口,逐 chunk 读取并推送。
     *
     * @param ticketId 工单 ID
     * @param ticketTitle 工单标题
     * @param ticketDesc 工单描述
     * @param customerUser 客户用户名
     * @param recentHistory 最近聊天历史
     * @return 完整的 AI 回复内容(流结束后供持久化)
     */
    public String streamReplyAndSend(Long ticketId, String ticketTitle, String ticketDesc,
                                      String customerUser, List<Message> recentHistory) {
        try {
            List<Map<String, String>> messages = buildContextMessages(ticketTitle, ticketDesc, recentHistory);

            Map<String, Object> body = new HashMap<>();
            body.put("model", model);
            body.put("messages", messages);
            body.put("temperature", 0.7);
            body.put("stream", true);

            // 使用 RestClient 的 exchange 逐行读取 SSE 流
            StringBuilder fullContent = new StringBuilder();

            restClient.post()
                    .uri(baseUrl + "/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .exchange((request, response) -> {
                        try (var reader = new java.io.BufferedReader(
                                new java.io.InputStreamReader(response.getBody()))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (line.startsWith("data: ")) {
                                    String data = line.substring(6).trim();
                                    if ("[DONE]".equals(data)) break;
                                    try {
                                        var chunk = new ObjectMapper()
                                                .readValue(data, StreamChunk.class);
                                        if (chunk.choices != null && !chunk.choices.isEmpty()) {
                                            String delta = chunk.choices.get(0).delta.content;
                                            if (delta != null && !delta.isEmpty()) {
                                                fullContent.append(delta);
                                                // 逐 chunk 推送
                                                pushStreamChunk(ticketId, customerUser, delta);
                                            }
                                        }
                                    } catch (Exception ignored) {}
                                }
                            }
                        }
                        return null;
                    });

            // 流结束后持久化完整消息
            String content = fullContent.toString();
            if (!content.isBlank()) {
                chatService.save(ticketId, AI_USER, customerUser, content, true);
            }
            return content;

        } catch (Exception e) {
            System.err.println("[AI流式回复失败] ticketId=" + ticketId + ", error=" + e.getMessage());
            return "";
        }
    }

    /**
     * 工单自动分类:根据标题+描述,让 AI 输出分类标签,自动关联到工单。
     */
    @Async
    public void classifyTicket(Long ticketId) {
        try {
            Ticket ticket = ticketRepository.findById(ticketId).orElse(null);
            if (ticket == null) return;

            String input = "标题: " + ticket.getTitle()
                    + "\n描述: " + (ticket.getDescription() != null ? ticket.getDescription() : "无");

            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "system", "content", CLASSIFY_PROMPT),
                            Map.of("role", "user", "content", input)
                    ),
                    "temperature", 0.3
            );

            ChatResponse resp = restClient.post()
                    .uri(baseUrl + "/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(ChatResponse.class);

            if (resp == null || resp.choices == null || resp.choices.isEmpty()) return;

            String tagStr = resp.choices.get(0).message.content;
            if (tagStr == null || tagStr.isBlank()) return;

            // 解析标签(逗号分隔)
            Set<Tag> tags = Arrays.stream(tagStr.split("[,，]"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(name -> tagRepository.findByName(name)
                            .orElseGet(() -> tagRepository.save(new Tag(name, null))))
                    .collect(Collectors.toSet());

            // 合并到工单已有标签
            ticket.getTags().addAll(tags);
            ticketRepository.save(ticket);

        } catch (Exception e) {
            System.err.println("[AI自动分类失败] ticketId=" + ticketId + ", error=" + e.getMessage());
        }
    }

    // ===== 内部方法 =====

    private List<Map<String, String>> buildContextMessages(String ticketTitle, String ticketDesc,
                                                            List<Message> recentHistory) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
        String context = "【工单背景】标题: " + (ticketTitle != null ? ticketTitle : "")
                + "；描述: " + (ticketDesc != null && !ticketDesc.isBlank() ? ticketDesc : "无");
        messages.add(Map.of("role", "system", "content", context));

        if (recentHistory != null) {
            int start = Math.max(0, recentHistory.size() - 10);
            for (int i = start; i < recentHistory.size(); i++) {
                Message m = recentHistory.get(i);
                String role = Boolean.TRUE.equals(m.getIsAi()) ? "assistant" : "user";
                messages.add(Map.of("role", role, "content", m.getContent()));
            }
        }
        return messages;
    }

    private void sendAiMessage(Long ticketId, String customerUser, String aiContent) {
        chatService.save(ticketId, AI_USER, customerUser, aiContent, true);

        ChatMessage aiMsg = new ChatMessage();
        aiMsg.setTicketId(ticketId);
        aiMsg.setFrom(AI_USER);
        aiMsg.setTo(customerUser);
        aiMsg.setContent(aiContent);
        aiMsg.setType("CHAT");
        aiMsg.setIsAi(true);
        aiMsg.setTimestamp(LocalDateTime.now());

        messagingTemplate.convertAndSendToUser(customerUser, "/queue/messages", aiMsg);
    }

    private void pushStreamChunk(Long ticketId, String customerUser, String delta) {
        ChatMessage chunk = new ChatMessage();
        chunk.setTicketId(ticketId);
        chunk.setFrom(AI_USER);
        chunk.setTo(customerUser);
        chunk.setContent(delta);
        chunk.setType("AI_STREAM");
        chunk.setIsAi(true);
        chunk.setTimestamp(LocalDateTime.now());

        messagingTemplate.convertAndSendToUser(customerUser, "/queue/messages", chunk);
    }

    // ===== OpenAI 兼容响应结构 =====
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatResponse(List<Choice> choices) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(ChatCompletionMsg message) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatCompletionMsg(String role, String content) {}

    /** 流式 chunk 结构 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record StreamChunk(List<StreamChoice> choices) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record StreamChoice(StreamDelta delta) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record StreamDelta(String content) {}
}
