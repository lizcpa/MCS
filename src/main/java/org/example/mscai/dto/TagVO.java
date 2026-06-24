package org.example.mscai.dto;

import lombok.Data;
import org.example.mscai.entity.Tag;

@Data
public class TagVO {

    private Long id;
    private String name;
    private String color;

    public static TagVO from(Tag tag) {
        TagVO vo = new TagVO();
        vo.setId(tag.getId());
        vo.setName(tag.getName());
        vo.setColor(tag.getColor());
        return vo;
    }
}
