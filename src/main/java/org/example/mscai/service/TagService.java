package org.example.mscai.service;

import org.example.mscai.dto.TagVO;
import org.example.mscai.entity.Tag;
import org.example.mscai.entity.Ticket;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.TagRepository;
import org.example.mscai.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TagService {

    private final TagRepository tagRepository;
    private final TicketRepository ticketRepository;

    public TagService(TagRepository tagRepository, TicketRepository ticketRepository) {
        this.tagRepository = tagRepository;
        this.ticketRepository = ticketRepository;
    }

    /** 获取所有标签 */
    public List<TagVO> listAll() {
        return tagRepository.findAll().stream().map(TagVO::from).toList();
    }

    /** 创建标签(如果已存在则返回已有的) */
    @Transactional
    public TagVO createOrGet(String name, String color) {
        return tagRepository.findByName(name)
                .map(TagVO::from)
                .orElseGet(() -> {
                    Tag tag = new Tag();
                    tag.setName(name);
                    tag.setColor(color);
                    return TagVO.from(tagRepository.save(tag));
                });
    }

    /** 更新工单标签(整体替换) */
    @Transactional
    public List<TagVO> updateTicketTags(Long ticketId, List<String> tagNames) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new BusinessException("工单不存在: " + ticketId));

        Set<Tag> tags = tagNames.stream()
                .map(name -> tagRepository.findByName(name)
                        .orElseGet(() -> {
                            Tag t = new Tag();
                            t.setName(name);
                            return tagRepository.save(t);
                        }))
                .collect(Collectors.toSet());

        ticket.setTags(tags);
        ticketRepository.save(ticket);
        return tags.stream().map(TagVO::from).toList();
    }
}
