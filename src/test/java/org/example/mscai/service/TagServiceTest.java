package org.example.mscai.service;

import org.example.mscai.dto.TagVO;
import org.example.mscai.entity.Tag;
import org.example.mscai.entity.Ticket;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.TagRepository;
import org.example.mscai.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TagService 单元测试")
class TagServiceTest {

    @Mock private TagRepository tagRepository;
    @Mock private TicketRepository ticketRepository;
    @InjectMocks private TagService tagService;

    private Ticket sampleTicket;

    @BeforeEach
    void setUp() {
        sampleTicket = new Ticket();
        sampleTicket.setId(1L);
        sampleTicket.setTitle("测试");
        sampleTicket.setTags(new HashSet<>());
    }

    @Nested
    @DisplayName("listAll - 获取所有标签")
    class ListAllTests {

        @Test
        @DisplayName("正常获取标签列表")
        void listAll_success() {
            Tag t1 = new Tag();
            t1.setId(1L);
            t1.setName("bug");
            Tag t2 = new Tag();
            t2.setId(2L);
            t2.setName("feature");

            when(tagRepository.findAll()).thenReturn(List.of(t1, t2));

            List<TagVO> result = tagService.listAll();

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getName()).isEqualTo("bug");
        }
    }

    @Nested
    @DisplayName("createOrGet - 创建或获取标签")
    class CreateOrGetTests {

        @Test
        @DisplayName("标签已存在时返回已有的")
        void createOrGet_existing() {
            Tag existing = new Tag();
            existing.setId(1L);
            existing.setName("bug");

            when(tagRepository.findByName("bug")).thenReturn(Optional.of(existing));

            TagVO vo = tagService.createOrGet("bug", "red");

            assertThat(vo.getName()).isEqualTo("bug");
            verify(tagRepository, never()).save(any());
        }

        @Test
        @DisplayName("标签不存在时创建新的")
        void createOrGet_new() {
            when(tagRepository.findByName("new-tag")).thenReturn(Optional.empty());
            when(tagRepository.save(any(Tag.class))).thenAnswer(inv -> {
                Tag t = inv.getArgument(0);
                t.setId(1L);
                return t;
            });

            TagVO vo = tagService.createOrGet("new-tag", "blue");

            assertThat(vo.getName()).isEqualTo("new-tag");
            verify(tagRepository).save(any(Tag.class));
        }
    }

    @Nested
    @DisplayName("updateTicketTags - 更新工单标签")
    class UpdateTicketTagsTests {

        @Test
        @DisplayName("正常更新标签")
        void updateTicketTags_success() {
            Tag bugTag = new Tag();
            bugTag.setId(1L);
            bugTag.setName("bug");

            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));
            when(tagRepository.findByName("bug")).thenReturn(Optional.of(bugTag));
            when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

            List<TagVO> result = tagService.updateTicketTags(1L, List.of("bug"));

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getName()).isEqualTo("bug");
        }

        @Test
        @DisplayName("工单不存在时抛异常")
        void updateTicketTags_ticketNotFound() {
            when(ticketRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> tagService.updateTicketTags(999L, List.of("bug")))
                    .isInstanceOf(BusinessException.class);
        }

        @Test
        @DisplayName("标签不存在时自动创建")
        void updateTicketTags_autoCreate() {
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));
            when(tagRepository.findByName("new-tag")).thenReturn(Optional.empty());
            when(tagRepository.save(any(Tag.class))).thenAnswer(inv -> {
                Tag t = inv.getArgument(0);
                t.setId(2L);
                return t;
            });
            when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

            List<TagVO> result = tagService.updateTicketTags(1L, List.of("new-tag"));

            assertThat(result).hasSize(1);
            verify(tagRepository).save(any(Tag.class));
        }
    }
}
