package org.example.mscai.controller;

import org.example.mscai.repository.TicketRepository;
import org.example.mscai.service.AIService;
import org.example.mscai.service.ChatService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AiController 单元测试")
class AiControllerTest {

    @Mock private AIService aiService;
    @Mock private ChatService chatService;
    @Mock private TicketRepository ticketRepository;
    @InjectMocks private AiController aiController;

    private MockMvc mockMvc;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(aiController).build();
    }

    @Nested
    @DisplayName("streamReply - SSE 流式回复")
    class StreamReplyTests {

        @Test
        @DisplayName("SSE 端点返回 text/event-stream")
        void streamReply_returnsSseContentType() throws Exception {
            mockMvc.perform(get("/ai/stream")
                            .param("ticketId", "1")
                            .param("toUser", "alice"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.TEXT_EVENT_STREAM));
        }
    }

    @Nested
    @DisplayName("classifyTicket - 手动触发分类")
    class ClassifyTicketTests {

        @Test
        @DisplayName("手动分类返回 200")
        void classifyTicket_success() throws Exception {
            mockMvc.perform(post("/ai/classify")
                            .param("ticketId", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("分类任务已提交"));

            verify(aiService).classifyTicket(1L);
        }
    }
}
