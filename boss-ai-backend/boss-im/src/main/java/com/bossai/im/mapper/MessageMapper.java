package com.bossai.im.mapper;

import com.bossai.im.entity.MessageEntity;
import org.apache.ibatis.annotations.*;

import java.time.OffsetDateTime;
import java.util.List;

public interface MessageMapper {

    int insertMessage(MessageEntity m);

    MessageEntity selectByMsgId(@Param("id") Long id);

    MessageEntity selectByClientMsgId(@Param("convId") Long convId, @Param("clientMsgId") String clientMsgId);

    long selectMaxSeq(@Param("convId") Long convId);

    List<MessageEntity> selectLatest(@Param("convId") Long convId, @Param("limit") int limit);

    List<MessageEntity> selectBefore(@Param("convId") Long convId, @Param("beforeSeq") Long beforeSeq, @Param("limit") int limit);

    List<MessageEntity> selectAfter(@Param("convId") Long convId, @Param("afterSeq") Long afterSeq, @Param("limit") int limit);

    int countUnreadAfter(@Param("convId") Long convId, @Param("afterSeq") Long afterSeq, @Param("otherRole") int otherRole);

    int markRecalled(@Param("id") Long id);

    int updateContent(@Param("id") Long id, @Param("content") String content);

    MessageEntity selectContactMessage(@Param("convId") Long convId, @Param("exchangeId") Long exchangeId);

    long countByCreatedRange(@Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to);
}
