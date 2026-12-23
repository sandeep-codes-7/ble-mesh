package com.meshlink.app.data.local;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Boolean;
import java.lang.Class;
import java.lang.Double;
import java.lang.Exception;
import java.lang.Integer;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class MessageDao_Impl implements MessageDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<MessageEntity> __insertionAdapterOfMessageEntity;

  private final SharedSQLiteStatement __preparedStmtOfUpdateStatus;

  private final SharedSQLiteStatement __preparedStmtOfUpdateVerification;

  private final SharedSQLiteStatement __preparedStmtOfUpdateVerificationCounts;

  public MessageDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfMessageEntity = new EntityInsertionAdapter<MessageEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR IGNORE INTO `sos_messages` (`packetId`,`senderId`,`senderName`,`senderLat`,`senderLon`,`body`,`isSosAlert`,`timestamp`,`ttl`,`hops`,`isOutgoing`,`status`,`approvalsCount`,`denialsCount`,`myVote`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final MessageEntity entity) {
        statement.bindString(1, entity.getPacketId());
        statement.bindString(2, entity.getSenderId());
        statement.bindString(3, entity.getSenderName());
        if (entity.getSenderLat() == null) {
          statement.bindNull(4);
        } else {
          statement.bindDouble(4, entity.getSenderLat());
        }
        if (entity.getSenderLon() == null) {
          statement.bindNull(5);
        } else {
          statement.bindDouble(5, entity.getSenderLon());
        }
        statement.bindString(6, entity.getBody());
        final int _tmp = entity.isSosAlert() ? 1 : 0;
        statement.bindLong(7, _tmp);
        statement.bindLong(8, entity.getTimestamp());
        statement.bindLong(9, entity.getTtl());
        statement.bindLong(10, entity.getHops());
        final int _tmp_1 = entity.isOutgoing() ? 1 : 0;
        statement.bindLong(11, _tmp_1);
        statement.bindString(12, entity.getStatus());
        statement.bindLong(13, entity.getApprovalsCount());
        statement.bindLong(14, entity.getDenialsCount());
        final Integer _tmp_2 = entity.getMyVote() == null ? null : (entity.getMyVote() ? 1 : 0);
        if (_tmp_2 == null) {
          statement.bindNull(15);
        } else {
          statement.bindLong(15, _tmp_2);
        }
      }
    };
    this.__preparedStmtOfUpdateStatus = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "UPDATE sos_messages SET status = ? WHERE packetId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfUpdateVerification = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "UPDATE sos_messages SET approvalsCount = ?, denialsCount = ?, myVote = ? WHERE packetId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfUpdateVerificationCounts = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "UPDATE sos_messages SET approvalsCount = ?, denialsCount = ? WHERE packetId = ?";
        return _query;
      }
    };
  }

  @Override
  public Object insertMessage(final MessageEntity message,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfMessageEntity.insert(message);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateStatus(final String packetId, final String status,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfUpdateStatus.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, status);
        _argIndex = 2;
        _stmt.bindString(_argIndex, packetId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfUpdateStatus.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object updateVerification(final String packetId, final int approvals, final int denials,
      final Boolean myVote, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfUpdateVerification.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, approvals);
        _argIndex = 2;
        _stmt.bindLong(_argIndex, denials);
        _argIndex = 3;
        final Integer _tmp = myVote == null ? null : (myVote ? 1 : 0);
        if (_tmp == null) {
          _stmt.bindNull(_argIndex);
        } else {
          _stmt.bindLong(_argIndex, _tmp);
        }
        _argIndex = 4;
        _stmt.bindString(_argIndex, packetId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfUpdateVerification.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object updateVerificationCounts(final String packetId, final int approvals,
      final int denials, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfUpdateVerificationCounts.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, approvals);
        _argIndex = 2;
        _stmt.bindLong(_argIndex, denials);
        _argIndex = 3;
        _stmt.bindString(_argIndex, packetId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfUpdateVerificationCounts.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<MessageEntity>> observeAllMessages() {
    final String _sql = "SELECT * FROM sos_messages ORDER BY timestamp ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"sos_messages"}, new Callable<List<MessageEntity>>() {
      @Override
      @NonNull
      public List<MessageEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPacketId = CursorUtil.getColumnIndexOrThrow(_cursor, "packetId");
          final int _cursorIndexOfSenderId = CursorUtil.getColumnIndexOrThrow(_cursor, "senderId");
          final int _cursorIndexOfSenderName = CursorUtil.getColumnIndexOrThrow(_cursor, "senderName");
          final int _cursorIndexOfSenderLat = CursorUtil.getColumnIndexOrThrow(_cursor, "senderLat");
          final int _cursorIndexOfSenderLon = CursorUtil.getColumnIndexOrThrow(_cursor, "senderLon");
          final int _cursorIndexOfBody = CursorUtil.getColumnIndexOrThrow(_cursor, "body");
          final int _cursorIndexOfIsSosAlert = CursorUtil.getColumnIndexOrThrow(_cursor, "isSosAlert");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfTtl = CursorUtil.getColumnIndexOrThrow(_cursor, "ttl");
          final int _cursorIndexOfHops = CursorUtil.getColumnIndexOrThrow(_cursor, "hops");
          final int _cursorIndexOfIsOutgoing = CursorUtil.getColumnIndexOrThrow(_cursor, "isOutgoing");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfApprovalsCount = CursorUtil.getColumnIndexOrThrow(_cursor, "approvalsCount");
          final int _cursorIndexOfDenialsCount = CursorUtil.getColumnIndexOrThrow(_cursor, "denialsCount");
          final int _cursorIndexOfMyVote = CursorUtil.getColumnIndexOrThrow(_cursor, "myVote");
          final List<MessageEntity> _result = new ArrayList<MessageEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final MessageEntity _item;
            final String _tmpPacketId;
            _tmpPacketId = _cursor.getString(_cursorIndexOfPacketId);
            final String _tmpSenderId;
            _tmpSenderId = _cursor.getString(_cursorIndexOfSenderId);
            final String _tmpSenderName;
            _tmpSenderName = _cursor.getString(_cursorIndexOfSenderName);
            final Double _tmpSenderLat;
            if (_cursor.isNull(_cursorIndexOfSenderLat)) {
              _tmpSenderLat = null;
            } else {
              _tmpSenderLat = _cursor.getDouble(_cursorIndexOfSenderLat);
            }
            final Double _tmpSenderLon;
            if (_cursor.isNull(_cursorIndexOfSenderLon)) {
              _tmpSenderLon = null;
            } else {
              _tmpSenderLon = _cursor.getDouble(_cursorIndexOfSenderLon);
            }
            final String _tmpBody;
            _tmpBody = _cursor.getString(_cursorIndexOfBody);
            final boolean _tmpIsSosAlert;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsSosAlert);
            _tmpIsSosAlert = _tmp != 0;
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final int _tmpTtl;
            _tmpTtl = _cursor.getInt(_cursorIndexOfTtl);
            final int _tmpHops;
            _tmpHops = _cursor.getInt(_cursorIndexOfHops);
            final boolean _tmpIsOutgoing;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfIsOutgoing);
            _tmpIsOutgoing = _tmp_1 != 0;
            final String _tmpStatus;
            _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            final int _tmpApprovalsCount;
            _tmpApprovalsCount = _cursor.getInt(_cursorIndexOfApprovalsCount);
            final int _tmpDenialsCount;
            _tmpDenialsCount = _cursor.getInt(_cursorIndexOfDenialsCount);
            final Boolean _tmpMyVote;
            final Integer _tmp_2;
            if (_cursor.isNull(_cursorIndexOfMyVote)) {
              _tmp_2 = null;
            } else {
              _tmp_2 = _cursor.getInt(_cursorIndexOfMyVote);
            }
            _tmpMyVote = _tmp_2 == null ? null : _tmp_2 != 0;
            _item = new MessageEntity(_tmpPacketId,_tmpSenderId,_tmpSenderName,_tmpSenderLat,_tmpSenderLon,_tmpBody,_tmpIsSosAlert,_tmpTimestamp,_tmpTtl,_tmpHops,_tmpIsOutgoing,_tmpStatus,_tmpApprovalsCount,_tmpDenialsCount,_tmpMyVote);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getByPacketId(final String packetId,
      final Continuation<? super MessageEntity> $completion) {
    final String _sql = "SELECT * FROM sos_messages WHERE packetId = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, packetId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<MessageEntity>() {
      @Override
      @Nullable
      public MessageEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPacketId = CursorUtil.getColumnIndexOrThrow(_cursor, "packetId");
          final int _cursorIndexOfSenderId = CursorUtil.getColumnIndexOrThrow(_cursor, "senderId");
          final int _cursorIndexOfSenderName = CursorUtil.getColumnIndexOrThrow(_cursor, "senderName");
          final int _cursorIndexOfSenderLat = CursorUtil.getColumnIndexOrThrow(_cursor, "senderLat");
          final int _cursorIndexOfSenderLon = CursorUtil.getColumnIndexOrThrow(_cursor, "senderLon");
          final int _cursorIndexOfBody = CursorUtil.getColumnIndexOrThrow(_cursor, "body");
          final int _cursorIndexOfIsSosAlert = CursorUtil.getColumnIndexOrThrow(_cursor, "isSosAlert");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfTtl = CursorUtil.getColumnIndexOrThrow(_cursor, "ttl");
          final int _cursorIndexOfHops = CursorUtil.getColumnIndexOrThrow(_cursor, "hops");
          final int _cursorIndexOfIsOutgoing = CursorUtil.getColumnIndexOrThrow(_cursor, "isOutgoing");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfApprovalsCount = CursorUtil.getColumnIndexOrThrow(_cursor, "approvalsCount");
          final int _cursorIndexOfDenialsCount = CursorUtil.getColumnIndexOrThrow(_cursor, "denialsCount");
          final int _cursorIndexOfMyVote = CursorUtil.getColumnIndexOrThrow(_cursor, "myVote");
          final MessageEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpPacketId;
            _tmpPacketId = _cursor.getString(_cursorIndexOfPacketId);
            final String _tmpSenderId;
            _tmpSenderId = _cursor.getString(_cursorIndexOfSenderId);
            final String _tmpSenderName;
            _tmpSenderName = _cursor.getString(_cursorIndexOfSenderName);
            final Double _tmpSenderLat;
            if (_cursor.isNull(_cursorIndexOfSenderLat)) {
              _tmpSenderLat = null;
            } else {
              _tmpSenderLat = _cursor.getDouble(_cursorIndexOfSenderLat);
            }
            final Double _tmpSenderLon;
            if (_cursor.isNull(_cursorIndexOfSenderLon)) {
              _tmpSenderLon = null;
            } else {
              _tmpSenderLon = _cursor.getDouble(_cursorIndexOfSenderLon);
            }
            final String _tmpBody;
            _tmpBody = _cursor.getString(_cursorIndexOfBody);
            final boolean _tmpIsSosAlert;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsSosAlert);
            _tmpIsSosAlert = _tmp != 0;
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final int _tmpTtl;
            _tmpTtl = _cursor.getInt(_cursorIndexOfTtl);
            final int _tmpHops;
            _tmpHops = _cursor.getInt(_cursorIndexOfHops);
            final boolean _tmpIsOutgoing;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfIsOutgoing);
            _tmpIsOutgoing = _tmp_1 != 0;
            final String _tmpStatus;
            _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            final int _tmpApprovalsCount;
            _tmpApprovalsCount = _cursor.getInt(_cursorIndexOfApprovalsCount);
            final int _tmpDenialsCount;
            _tmpDenialsCount = _cursor.getInt(_cursorIndexOfDenialsCount);
            final Boolean _tmpMyVote;
            final Integer _tmp_2;
            if (_cursor.isNull(_cursorIndexOfMyVote)) {
              _tmp_2 = null;
            } else {
              _tmp_2 = _cursor.getInt(_cursorIndexOfMyVote);
            }
            _tmpMyVote = _tmp_2 == null ? null : _tmp_2 != 0;
            _result = new MessageEntity(_tmpPacketId,_tmpSenderId,_tmpSenderName,_tmpSenderLat,_tmpSenderLon,_tmpBody,_tmpIsSosAlert,_tmpTimestamp,_tmpTtl,_tmpHops,_tmpIsOutgoing,_tmpStatus,_tmpApprovalsCount,_tmpDenialsCount,_tmpMyVote);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
