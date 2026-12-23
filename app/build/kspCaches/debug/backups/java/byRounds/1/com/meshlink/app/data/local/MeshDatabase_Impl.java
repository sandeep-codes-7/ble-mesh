package com.meshlink.app.data.local;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class MeshDatabase_Impl extends MeshDatabase {
  private volatile MessageDao _messageDao;

  private volatile SosVoteDao _sosVoteDao;

  private volatile SeenPacketDao _seenPacketDao;

  private volatile OutboxDao _outboxDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(2) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `sos_messages` (`packetId` TEXT NOT NULL, `senderId` TEXT NOT NULL, `senderName` TEXT NOT NULL, `senderLat` REAL, `senderLon` REAL, `body` TEXT NOT NULL, `isSosAlert` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `ttl` INTEGER NOT NULL, `hops` INTEGER NOT NULL, `isOutgoing` INTEGER NOT NULL, `status` TEXT NOT NULL, `approvalsCount` INTEGER NOT NULL, `denialsCount` INTEGER NOT NULL, `myVote` INTEGER, PRIMARY KEY(`packetId`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `sos_votes` (`sosPacketId` TEXT NOT NULL, `voterId` TEXT NOT NULL, `approved` INTEGER NOT NULL, `votedAtMs` INTEGER NOT NULL, PRIMARY KEY(`sosPacketId`, `voterId`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `seen_packets` (`packetId` TEXT NOT NULL, `seenAtMs` INTEGER NOT NULL, PRIMARY KEY(`packetId`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `outbox_packets` (`packetId` TEXT NOT NULL, `wireBytes` BLOB NOT NULL, `createdAtMs` INTEGER NOT NULL, PRIMARY KEY(`packetId`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '46e82d670f174cbb9117ee04b2e2ab7a')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `sos_messages`");
        db.execSQL("DROP TABLE IF EXISTS `sos_votes`");
        db.execSQL("DROP TABLE IF EXISTS `seen_packets`");
        db.execSQL("DROP TABLE IF EXISTS `outbox_packets`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsSosMessages = new HashMap<String, TableInfo.Column>(15);
        _columnsSosMessages.put("packetId", new TableInfo.Column("packetId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("senderId", new TableInfo.Column("senderId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("senderName", new TableInfo.Column("senderName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("senderLat", new TableInfo.Column("senderLat", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("senderLon", new TableInfo.Column("senderLon", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("body", new TableInfo.Column("body", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("isSosAlert", new TableInfo.Column("isSosAlert", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("timestamp", new TableInfo.Column("timestamp", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("ttl", new TableInfo.Column("ttl", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("hops", new TableInfo.Column("hops", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("isOutgoing", new TableInfo.Column("isOutgoing", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("status", new TableInfo.Column("status", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("approvalsCount", new TableInfo.Column("approvalsCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("denialsCount", new TableInfo.Column("denialsCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosMessages.put("myVote", new TableInfo.Column("myVote", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSosMessages = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSosMessages = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSosMessages = new TableInfo("sos_messages", _columnsSosMessages, _foreignKeysSosMessages, _indicesSosMessages);
        final TableInfo _existingSosMessages = TableInfo.read(db, "sos_messages");
        if (!_infoSosMessages.equals(_existingSosMessages)) {
          return new RoomOpenHelper.ValidationResult(false, "sos_messages(com.meshlink.app.data.local.MessageEntity).\n"
                  + " Expected:\n" + _infoSosMessages + "\n"
                  + " Found:\n" + _existingSosMessages);
        }
        final HashMap<String, TableInfo.Column> _columnsSosVotes = new HashMap<String, TableInfo.Column>(4);
        _columnsSosVotes.put("sosPacketId", new TableInfo.Column("sosPacketId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosVotes.put("voterId", new TableInfo.Column("voterId", "TEXT", true, 2, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosVotes.put("approved", new TableInfo.Column("approved", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSosVotes.put("votedAtMs", new TableInfo.Column("votedAtMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSosVotes = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSosVotes = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSosVotes = new TableInfo("sos_votes", _columnsSosVotes, _foreignKeysSosVotes, _indicesSosVotes);
        final TableInfo _existingSosVotes = TableInfo.read(db, "sos_votes");
        if (!_infoSosVotes.equals(_existingSosVotes)) {
          return new RoomOpenHelper.ValidationResult(false, "sos_votes(com.meshlink.app.data.local.SosVoteEntity).\n"
                  + " Expected:\n" + _infoSosVotes + "\n"
                  + " Found:\n" + _existingSosVotes);
        }
        final HashMap<String, TableInfo.Column> _columnsSeenPackets = new HashMap<String, TableInfo.Column>(2);
        _columnsSeenPackets.put("packetId", new TableInfo.Column("packetId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSeenPackets.put("seenAtMs", new TableInfo.Column("seenAtMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSeenPackets = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSeenPackets = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSeenPackets = new TableInfo("seen_packets", _columnsSeenPackets, _foreignKeysSeenPackets, _indicesSeenPackets);
        final TableInfo _existingSeenPackets = TableInfo.read(db, "seen_packets");
        if (!_infoSeenPackets.equals(_existingSeenPackets)) {
          return new RoomOpenHelper.ValidationResult(false, "seen_packets(com.meshlink.app.data.local.SeenPacketEntity).\n"
                  + " Expected:\n" + _infoSeenPackets + "\n"
                  + " Found:\n" + _existingSeenPackets);
        }
        final HashMap<String, TableInfo.Column> _columnsOutboxPackets = new HashMap<String, TableInfo.Column>(3);
        _columnsOutboxPackets.put("packetId", new TableInfo.Column("packetId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsOutboxPackets.put("wireBytes", new TableInfo.Column("wireBytes", "BLOB", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsOutboxPackets.put("createdAtMs", new TableInfo.Column("createdAtMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysOutboxPackets = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesOutboxPackets = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoOutboxPackets = new TableInfo("outbox_packets", _columnsOutboxPackets, _foreignKeysOutboxPackets, _indicesOutboxPackets);
        final TableInfo _existingOutboxPackets = TableInfo.read(db, "outbox_packets");
        if (!_infoOutboxPackets.equals(_existingOutboxPackets)) {
          return new RoomOpenHelper.ValidationResult(false, "outbox_packets(com.meshlink.app.data.local.OutboxPacketEntity).\n"
                  + " Expected:\n" + _infoOutboxPackets + "\n"
                  + " Found:\n" + _existingOutboxPackets);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "46e82d670f174cbb9117ee04b2e2ab7a", "b84602add240a256cbab8e61e6d61059");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "sos_messages","sos_votes","seen_packets","outbox_packets");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `sos_messages`");
      _db.execSQL("DELETE FROM `sos_votes`");
      _db.execSQL("DELETE FROM `seen_packets`");
      _db.execSQL("DELETE FROM `outbox_packets`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(MessageDao.class, MessageDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(SosVoteDao.class, SosVoteDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(SeenPacketDao.class, SeenPacketDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(OutboxDao.class, OutboxDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public MessageDao messageDao() {
    if (_messageDao != null) {
      return _messageDao;
    } else {
      synchronized(this) {
        if(_messageDao == null) {
          _messageDao = new MessageDao_Impl(this);
        }
        return _messageDao;
      }
    }
  }

  @Override
  public SosVoteDao sosVoteDao() {
    if (_sosVoteDao != null) {
      return _sosVoteDao;
    } else {
      synchronized(this) {
        if(_sosVoteDao == null) {
          _sosVoteDao = new SosVoteDao_Impl(this);
        }
        return _sosVoteDao;
      }
    }
  }

  @Override
  public SeenPacketDao seenPacketDao() {
    if (_seenPacketDao != null) {
      return _seenPacketDao;
    } else {
      synchronized(this) {
        if(_seenPacketDao == null) {
          _seenPacketDao = new SeenPacketDao_Impl(this);
        }
        return _seenPacketDao;
      }
    }
  }

  @Override
  public OutboxDao outboxDao() {
    if (_outboxDao != null) {
      return _outboxDao;
    } else {
      synchronized(this) {
        if(_outboxDao == null) {
          _outboxDao = new OutboxDao_Impl(this);
        }
        return _outboxDao;
      }
    }
  }
}
