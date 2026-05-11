package com.liudashi.liudashi_agent.rag;

import java.util.List;

/**
 * 本地联调用共用假知识（非生产数据）。后续可改为从文件 / 数据库导入。
 */
public final class FakeRagCorpus {

    private FakeRagCorpus() {
    }

    public static final List<String> LINES = List.of(
            "【免责声明】刘大师在线咨询仅供文化娱乐与交流参考，不构成医疗诊断、法律意见或金融投资建议。",
            "【八字】如需八字排盘，请提供公历出生年月日、出生时辰（若未知可说明「时辰不详」）与出生城市。",
            "【塔罗】塔罗解读需用户说明所使用牌阵及已抽到的牌面结果；本助手不代替实体抽牌。",
            "【服务时间】联调演示知识库条目：工作日 10:00–18:00 为示例服务时段（非真实营业承诺）。",
            "【收费说明】演示条目：正式服务定价以官网或合同为准，请勿以对话中的示例金额作为依据。"
    );
}
