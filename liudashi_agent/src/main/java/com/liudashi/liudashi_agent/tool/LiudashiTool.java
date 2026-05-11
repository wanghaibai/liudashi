package com.liudashi.liudashi_agent.tool;

/**
 * Liudashi Agent 可调用的<strong>原子工具</strong>：检索、HTTP、计算等单步能力。
 * 后续可映射到 LangChain4j {@code ToolSpecification} / 厂商 function calling。
 *
 * <p>与仓库根目录 {@code scripts/} 下联调脚本无关；后者仅开发者本机使用。</p>
 */
public interface LiudashiTool {

    /** 稳定标识，用于注册表与日志 */
    String id();

    /** 供模型或路由选择时阅读的简短说明 */
    String description();

    /**
     * 执行工具；入参形态随工具而定（可由编排层从用户句中解析后传入）。
     *
     * @return 注入对话或交给模型继续处理的文本结果
     */
    String execute(String userInput);
}
