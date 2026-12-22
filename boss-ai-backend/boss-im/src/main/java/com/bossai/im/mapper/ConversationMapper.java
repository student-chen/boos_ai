package com.bossai.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.im.entity.ConversationEntity;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

public interface ConversationMapper extends BaseMapper<ConversationEntity> {

    ConversationEntity selectByKey(@Param("convKey") String convKey);

    ConversationEntity selectByJobUserRecruiter(@Param("jobId") Long jobId, @Param("userId") Long userId, @Param("recruiterId") Long recruiterId);

    ConversationEntity selectForUpdate(@Param("id") Long id);

    List<ConversationEntity> selectUserList(@Param("userId") Long userId, @Param("limit") int limit, @Param("offset") int offset);

    long countUserList(@Param("userId") Long userId);

    List<ConversationEntity> selectRecruiterList(@Param("recruiterId") Long recruiterId, @Param("limit") int limit, @Param("offset") int offset);

    long countRecruiterList(@Param("recruiterId") Long recruiterId);

    /** senderRole=1（求职者）发送：招聘者未读+1，求职者已读推进 */
    int updateLastOnUserSend(@Param("id") Long id, @Param("msgId") Long msgId, @Param("msgType") Integer msgType,
                             @Param("preview") String preview, @Param("at") OffsetDateTime at, @Param("seq") Long seq);

    /** senderRole=2（招聘者）发送：求职者未读+1，招聘者已读推进 */
    int updateLastOnRecruiterSend(@Param("id") Long id, @Param("msgId") Long msgId, @Param("msgType") Integer msgType,
                                  @Param("preview") String preview, @Param("at") OffsetDateTime at, @Param("seq") Long seq);

    /** 系统消息（不产生未读） */
    int updateLastOnSystemSend(@Param("id") Long id, @Param("msgId") Long msgId, @Param("msgType") Integer msgType,
                               @Param("preview") String preview, @Param("at") OffsetDateTime at);

    int updateLastPreview(@Param("id") Long id, @Param("preview") String preview);

    int updateUserRead(@Param("id") Long id, @Param("seq") Long seq, @Param("unread") int unread);

    int updateRecruiterRead(@Param("id") Long id, @Param("seq") Long seq, @Param("unread") int unread);

    int updateContactStatus(@Param("id") Long id, @Param("contactStatus") Integer contactStatus);

    long sumUserUnread(@Param("userId") Long userId);

    long sumRecruiterUnread(@Param("recruiterId") Long recruiterId);

    long countUserUnreadConv(@Param("userId") Long userId);

    long countRecruiterUnreadConv(@Param("recruiterId") Long recruiterId);

    long countByCreatedRange(@Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to);
}
