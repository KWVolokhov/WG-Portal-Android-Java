package com.example.calendar4.records;

/**
 * Task 203: запись таблицы SYNC_QUEUE — дельта изменения локальной таблицы,
 * подлежащая выгрузке на сервер (и приёму с сервера в память).
 * Поля повторяют столбцы таблицы SYNC_QUEUE (ConstantsSQLDb.CREATE_TABLE_SYNC_QUEUE).
 */
public class SyncQueueRecord implements java.io.Serializable {

    public Integer id;           // AUTOINCREMENT номер в локальной таблице
    public Long created_at;      // время записи (миллисекунды, System.currentTimeMillis())
    public String table_name;    // имя таблицы-источника (CALPLAN, HISTORY, NOTEPLAN, HEALTHPLAN, LIVETYPE, CONTACTS, SMSCALPLAN, ...)
    public String record_id;     // номер исправляемой записи в таблице-источнике
    public String operation;     // 'INSERT', 'UPDATE', 'DELETE'
    public String delta_json;    // готовый JSON только с изменёнными полями

    public SyncQueueRecord() {
    }

    public SyncQueueRecord(Integer id, Long created_at, String table_name, String record_id,
                           String operation, String delta_json) {
        this.id = id;
        this.created_at = created_at;
        this.table_name = table_name;
        this.record_id = record_id;
        this.operation = operation;
        this.delta_json = delta_json;
    }

    @Override
    public String toString() {
        return "SyncQueueRecord{id=" + id + ", created_at=" + created_at +
                ", table_name='" + table_name + "', record_id='" + record_id +
                "', operation='" + operation + "', delta_json=" + delta_json + "}";
    }
}
