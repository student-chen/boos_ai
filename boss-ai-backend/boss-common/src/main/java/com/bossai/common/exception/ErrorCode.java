package com.bossai.common.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {
    SUCCESS(0, "ok", 200),

    BAD_REQUEST(10001, "参数校验失败", 400),
    BODY_NOT_READABLE(10002, "请求体格式错误", 400),
    MISSING_HEADER(10003, "缺少必要请求头", 400),
    UNAUTHORIZED(10401, "未登录或 Token 失效", 401),
    FORBIDDEN(10403, "无权限", 403),
    NOT_FOUND(10404, "资源不存在", 404),
    IDEMPOTENT_CONFLICT(10409, "重复提交/幂等冲突", 409),
    TOO_MANY_REQUESTS(10429, "请求过于频繁", 429),
    INTERNAL_ERROR(10500, "系统内部错误", 500),
    SERVICE_UNAVAILABLE(10501, "服务暂不可用（降级）", 503),

    CAPTCHA_ERROR(20001, "验证码错误或已过期", 400),
    SMS_TOO_FREQUENT(20002, "验证码发送过于频繁", 429),
    BAD_CREDENTIALS(20003, "账号或密码错误", 400),
    ACCOUNT_DISABLED(20004, "账号已被冻结/封禁", 403),
    LOGIN_TYPE_UNSUPPORTED(20005, "不支持的登录方式 / 未绑定手机号", 400),
    REFRESH_TOKEN_INVALID(20006, "刷新令牌无效，请重新登录", 401),
    GRAPH_CAPTCHA_ERROR(20007, "图形验证码错误", 400),

    COMPANY_NOT_VERIFIED(21001, "企业未认证或认证未通过", 403),
    NOT_COMPANY_MEMBER(21002, "非本企业成员或角色无权限", 403),
    COMPANY_STATUS_INVALID(21003, "企业当前状态不允许该操作", 400),
    COMPANY_MEMBER_LIMIT(21004, "企业成员数量已达上限", 400),

    JOB_NOT_FOUND(22001, "职位不存在或已下架", 404),
    JOB_STATUS_INVALID(22002, "职位当前状态不允许该操作", 400),
    JOB_ONLINE_LIMIT(22003, "在线职位数量已达上限", 400),
    JOB_REFRESH_LIMIT(22004, "今日免费刷新次数已用完", 400),
    JOB_SENSITIVE_WORD(22005, "内容包含违规敏感词", 400),
    JOB_REPEAT_OPERATION(22006, "请勿重复操作", 409),
    JOB_INVALID_PARAM(22007, "职位信息不合法", 400),

    RESUME_NOT_FOUND(23001, "简历不存在", 404),
    RESUME_ATTACHMENT_LIMIT(23002, "附件简历数量已达上限", 400),
    RESUME_FILE_TYPE(23003, "不支持的文件类型或大小", 400),
    RESUME_PARSE_FAILED(23004, "简历解析失败", 400),

    APP_DUPLICATE_APPLY(24001, "已投递过该职位", 409),
    APP_DAILY_LIMIT(24002, "今日投递次数已达上限", 429),
    APP_STATUS_INVALID(24003, "求职进展状态不允许该操作", 400),
    INTERVIEW_NOT_FOUND(24004, "面试不存在或已结束", 400),
    INTERVIEW_TIME_INVALID(24005, "面试时间不合法或已过期", 400),
    INTERVIEW_FEEDBACK_DUPLICATE(24006, "面试反馈已提交", 409),

    CONV_NOT_FOUND(25001, "会话不存在或无权访问", 404),
    IM_USER_BLOCKED(25002, "对方已将你拉黑，无法发送", 403),
    IM_SENSITIVE_BLOCKED(25003, "消息包含敏感词已被拦截", 400),
    IM_CHAT_DAILY_LIMIT(25004, "今日沟通次数已达上限", 429),
    CONTACT_EXCHANGE_STATUS_INVALID(25005, "联系方式交换状态不允许该操作", 400),
    CONTACT_EXCHANGE_DAILY_LIMIT(25006, "今日交换联系方式申请次数已达上限", 429),
    IM_SEND_TOO_FAST(25007, "消息发送过快或被禁言", 429),

    INSUFFICIENT_BALANCE(26001, "资产余额不足", 400),
    PACKAGE_NOT_FOUND(26002, "商品不存在或已下架", 400),
    ORDER_STATUS_INVALID(26003, "订单状态不允许该操作", 400),
    ORDER_ALREADY_PAID(26004, "支付回调重复或订单已支付", 409),
    PAY_CHANNEL_UNSUPPORTED(26005, "支付渠道不支持或未配置", 400),
    REFUND_AMOUNT_EXCEEDED(26006, "退款金额超出可退金额", 400),
    VIP_BENEFIT_REQUIRED(26007, "该功能为会员专属权益，请先开通会员", 403),
    VIP_BENEFIT_QUOTA_EXCEEDED(26008, "会员权益次数已用完", 429),

    NTC_TEMPLATE_NOT_FOUND(28001, "通知模板不存在", 404),
    NTC_BROADCAST_TOO_LARGE(28002, "推送目标人数超过单次上限", 400),

    FILE_BIZ_TYPE_INVALID(29001, "不支持的业务类型", 400),
    FILE_TYPE_NOT_ALLOWED(29002, "不支持的文件类型", 400),
    FILE_TOO_LARGE(29003, "文件大小超出限制", 400),
    FILE_NOT_FOUND(29004, "文件不存在", 404),
    FILE_FORBIDDEN(29005, "无权访问该文件", 403),
    FILE_EMPTY(29006, "文件内容为空", 400),
    FILE_PRESIGN_INVALID(29007, "上传凭证无效或已过期", 400),

    ADMIN_FORBIDDEN(27001, "后台权限不足", 403),
    ADMIN_DISABLED(27002, "后台账号已禁用", 403),
    AUDIT_STATUS_CHANGED(27003, "审核状态已变更，请刷新重试", 409),
    REPORT_HANDLED(27004, "工单已处理", 409);

    private final int code;
    private final String message;
    private final int httpStatus;

    ErrorCode(int code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }
}
