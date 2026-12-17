package com.qingjizhang.app.engine

import com.qingjizhang.app.data.Rule

/** 分类引擎：用户规则(高优先级) > 内置规则 > 默认"其他" */
object Classifier {

    /** 内置关键词 → 分类（可扩充） */
    val builtinRules: List<Rule> = listOf(
        // 餐饮
        rule("瑞幸", "food"), rule("星巴克", "food"), rule("咖啡", "food"), rule("奶茶", "food"),
        rule("喜茶", "food"), rule("蜜雪", "food"), rule("奈雪", "food"), rule("茶百道", "food"),
        rule("美团外卖", "food"), rule("饿了么", "food"), rule("外卖", "food"), rule("麦当劳", "food"),
        rule("肯德基", "food"), rule("必胜客", "food"), rule("海底捞", "food"), rule("火锅", "food"),
        rule("餐厅", "food"), rule("饭店", "food"), rule("食堂", "food"), rule("面馆", "food"),
        rule("烧烤", "food"), rule("餐饮", "food"), rule("早餐", "food"), rule("午餐", "food"), rule("晚餐", "food"),
        // 交通
        rule("滴滴", "transport"), rule("高德打车", "transport"), rule("曹操", "transport"), rule("T3出行", "transport"),
        rule("地铁", "transport"), rule("公交", "transport"), rule("高铁", "transport"), rule("铁路", "transport"),
        rule("12306", "transport"), rule("航空", "transport"), rule("机票", "transport"), rule("加油", "transport"),
        rule("中国石化", "transport"), rule("中国石油", "transport"), rule("停车", "transport"), rule("高速", "transport"),
        rule("单车", "transport"), rule("哈啰", "transport"), rule("打车", "transport"), rule("出行", "transport"),
        // 购物
        rule("淘宝", "shopping"), rule("天猫", "shopping"), rule("京东", "shopping"), rule("拼多多", "shopping"),
        rule("唯品会", "shopping"), rule("抖音电商", "shopping"), rule("优衣库", "shopping"), rule("超市", "shopping"),
        rule("便利店", "shopping"), rule("7-11", "shopping"), rule("全家", "shopping"), rule("罗森", "shopping"),
        rule("沃尔玛", "shopping"), rule("永辉", "shopping"), rule("盒马", "shopping"), rule("商场", "shopping"),
        rule("购物", "shopping"), rule("服饰", "shopping"), rule("鞋", "shopping"),
        // 居家/生活缴费
        rule("房租", "home"), rule("水费", "home"), rule("电费", "home"), rule("燃气", "home"),
        rule("物业", "home"), rule("宽带", "home"), rule("国家电网", "home"), rule("自来水", "home"),
        // 通讯
        rule("话费", "comm"), rule("中国移动", "comm"), rule("中国联通", "comm"), rule("中国电信", "comm"), rule("流量", "comm"),
        // 娱乐
        rule("电影", "entertain"), rule("猫眼", "entertain"), rule("淘票票", "entertain"), rule("游戏", "entertain"),
        rule("Steam", "entertain"), rule("腾讯视频", "entertain"), rule("爱奇艺", "entertain"), rule("网易云", "entertain"),
        rule("QQ音乐", "entertain"), rule("KTV", "entertain"), rule("会员", "entertain"), rule("门票", "entertain"),
        // 医疗
        rule("医院", "medical"), rule("药房", "medical"), rule("药店", "medical"), rule("挂号", "medical"), rule("体检", "medical"),
        // 教育
        rule("学费", "education"), rule("书店", "education"), rule("当当", "education"), rule("课程", "education"), rule("培训", "education"),
        // 收入
        rule("工资", "other"), rule("薪资", "other"), rule("报销", "other"), rule("红包", "other")
    ).mapIndexed { i, r -> r.copy(priority = 10) }

    private fun rule(keyword: String, categoryId: String) = Rule(keyword = keyword, categoryId = categoryId, priority = 10, builtin = true)

    /**
     * 分类：用户规则优先（priority 高的先匹配），其次内置规则，最后默认 other。
     * 关键词采用"包含"匹配，大小写不敏感。
     */
    fun classify(merchant: String, userRules: List<Rule>): String {
        val text = merchant.trim().lowercase()
        if (text.isEmpty()) return "other"

        val user = userRules.filter { it.priority > 10 }.sortedByDescending { it.priority }
        for (r in user) {
            if (text.contains(r.keyword.lowercase())) return r.categoryId
        }
        for (r in builtinRules) {
            if (text.contains(r.keyword.lowercase())) return r.categoryId
        }
        for (r in userRules) {
            if (text.contains(r.keyword.lowercase())) return r.categoryId
        }
        return "other"
    }
}
