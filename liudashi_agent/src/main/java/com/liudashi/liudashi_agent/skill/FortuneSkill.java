package com.liudashi.liudashi_agent.skill;

/**
 * 第二层 Skill 插件契约：后续可将八字排盘、塔罗解牌等实现为独立 Bean 并在编排层注册。
 */
public interface FortuneSkill {

    String id();

    /**
     * @param userInput 用户输入片段
     * @return 该技能产出的结构化说明（可由大模型再润色）
     */
    String run(String userInput);
}
