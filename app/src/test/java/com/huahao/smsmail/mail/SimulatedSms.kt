package com.huahao.smsmail.mail

import com.huahao.smsmail.data.SmsItem

/**
 * 测试用模拟短信数据：覆盖验证码、银行、快递、个人对话、运营商等典型场景。
 * 序号 1 为最新，每条间隔 7 分钟，模拟真实收件箱倒序排列。
 */
object SimulatedSms {

    private val RAW: List<Pair<String, String>> = listOf(
        "10690300" to "【验证码】您的验证码是 482913，5分钟内有效。请勿泄露给他人。如非本人操作请忽略。",
        "95588" to "【工商银行】您尾号 3721 的账户于 12月02日 14:32 转入人民币 3,500.00 元，余额 12,806.44 元。",
        "1065751801" to "【顺丰速运】您的快件 SF1234567890 已放置于丰巢柜（阳光花园 3 栋），取件码 8821，请及时领取。",
        "13812345678" to "晚上七点老地方吃饭，别迟到啊，我先去占位子。",
        "10086" to "【中国移动】您本月已使用流量 8.6GB，剩余 11.4GB；话费余额 46.20 元。回复 TD 退订。",
        "106980095188" to "【美团】您的外卖订单已送达，订单号 20261202001。祝您用餐愉快，期待您的评价。",
        "12123" to "【交管12123】您的机动车粤B·12345 检验有效期至 2027年01月，请及时办理年检业务。",
        "1065502088" to "【京东】您的订单 81234567890 已从广州分拣中心发出，预计明天 18:00 前送达。",
        "95533" to "【建设银行】您尾号 8899 的信用卡于 12月02日 09:15 消费人民币 268.00 元。如有疑问请致电客服。",
        "10010" to "【中国联通】尊敬的用户，您当前套餐内剩余国内流量 3.2GB，本月账单已出，点击查看详情。"
    )

    const val INTERVAL_MILLIS = 7 * 60 * 1000L

    /** 生成最近 [count] 条模拟短信，序号从 1 开始。 */
    fun latest(count: Int = 10, baseTime: Long = System.currentTimeMillis()): List<SmsItem> =
        RAW.take(count).mapIndexed { index, (address, body) ->
            SmsItem(
                index = index + 1,
                address = address,
                body = body,
                timestamp = baseTime - index * INTERVAL_MILLIS
            )
        }
}
