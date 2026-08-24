package com.yuntu.common.enums;

/**
 * 关账场景下的业务操作类型
 * <p>
 * 用于 MonthClosingService.checkCanOperate(...) 的差异化拦截：
 *   - SUBMIT：提交新单据（新增/重新提交），关账后默认拒绝
 *   - APPROVE：审批操作，关账后允许（受 allow_post_submit 控制）
 *   - PAY：付款操作，关账后允许（受 allow_post_submit 控制）
 *
 * 修改日期：2026-08-17
 * 修改原因：根据业务侧反馈细化关账拦截粒度，避免一刀切导致存量单据无法走完流程。
 *
 * @author finance-team
 */
public enum OperationType {

    /** 新提交报销单 / 出差申请 / 发票登记等"新增"操作 */
    SUBMIT,

    /** 审批操作（同意/驳回/转审等） */
    APPROVE,

    /** 付款操作（提交银行/重试/取消等） */
    PAY
}
