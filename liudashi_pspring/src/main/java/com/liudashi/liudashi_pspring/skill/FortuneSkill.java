package com.liudashi.liudashi_pspring.skill;

/**
 * 技能插件契约（与 liudashi_agent 对齐）；后续可接入八字、塔罗等独立 Bean。
 */
public interface FortuneSkill {

    String id();

    String run(String userInput);
}
