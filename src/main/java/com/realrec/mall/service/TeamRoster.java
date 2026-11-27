package com.realrec.mall.service;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 课程分工表：每位成员对应一个可独立演示的推荐链路模块。
 */
@Component
public class TeamRoster {

    public record Member(String code, String name, String role, String duty,
                         String tech, String demo, String implement, String href, String color) {
        public String getInitial() {
            return name == null || name.isBlank() ? code : name.substring(0, 1);
        }
    }

    private final List<Member> members = List.of(
            new Member("A", "陈威州", "特征工程", "特征抽取 / 特征存储",
                    "Spring Boot + Redis + Flink",
                    "实时特征 + AI 自动特征生成",
                    "行为聚合 · 偏好特征 · 在线拼接",
                    "/team/features", "#8A5A3B"),
            new Member("B", "都宣浩", "召回排序", "协同过滤 / 矩阵分解 / 召回",
                    "Spring Boot + Faiss + 向量",
                    "多路召回 + AI 深度召回",
                    "共现召回 · 内容召回 · 热度召回",
                    "/team/recall", "#315C6B"),
            new Member("C", "陈子晗", "AB 实验", "实验配置 / 流量分配",
                    "React + 实验 + 统计",
                    "多臂老虎机 + AI 实验分析",
                    "稳定分桶 · 权重实验 · 指标对比",
                    "/team/experiment", "#B8822F"),
            new Member("D", "潘佳明", "移动推荐", "推荐列表 / 个性化首页",
                    "Flutter + 列表 + 个性化",
                    "场景感知 + AI 多目标优化",
                    "H5 场景流 · 点击/停留预估",
                    "/team/mobile", "#3F6B4F"),
            new Member("E", "黄艺轩", "模型管理", "模型注册 / 版本 / 评估",
                    "Python + MLflow + 管理",
                    "Shadow 部署 + AI AutoML",
                    "版本注册 · 影子评估 · 上线切换",
                    "/team/models", "#7A5B6E")
    );

    public List<Member> members() {
        return members;
    }
}
