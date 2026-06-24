package org.example.mscai.entity;

/**
 * 系统角色枚举
 * ADMIN  — 全部菜单,所有操作
 * AGENT  — 工单管理 + 聊天工作台 + 个人数据,仅能处理分配给自己的工单
 * VIEWER — 仅看板报表,只读
 */
public enum Role {
    ADMIN,
    AGENT,
    VIEWER
}
