# Архитектура Синхронизации с Сервером (WG-Portal-Android-Java)

> Назначение файла: описание текущего состояния и целевой схемы обмена данными с сервером.
> Файл заполняется по мере реализации. Обновлять после КАЖДОЙ задачи, затронувшей синхронизацию/сервер (чек-лист в конце).
> Схема UI — в `ArchitectureUI.md`, локальный BackEnd — в `ArchitectureLocalBackEnd.md`.

## 0. Текущее состояние (кратко для ИИ)

- Task 143: первая фаза серверной синхронизации реализована — класс `SynchroCal` (POST JSON `CalParamRecord` на сервер, Basic-авторизация). Классов SyncAdapter/WorkManager/OkHttp/Retrofit/Volley в проекте НЕТ; транспорт — `HttpURLConnection`.
- Приложение работает автономно на локальной SQLite `WGPlanDatabase.db`.
- Единственная сетевая функция: `RussianHolidaysFetcher` — загрузка нерабочих дней производственного календаря (HTTP GET через `HttpURLConnection`, API нерабочих дней: год/CountryCode=RU) в таблицу HOLIDAYS. Разрешения: `INTERNET`, `ACCESS_NETWORK_STATE`. Task 144: с 1 сентября текущего года загружается также следующий год (`fetchHolidaysForYears` — объединённый результат; список лет — `yearsToFetch()`). Таймауты 30 с connect / 30 с read с до 2 повторов при таймауте. При ошибке одного года загрузка продолжается для следующего года (исправление Task 153). Поддерживается фолбэк на резервные шлюзы (в т.ч. .ru-домены) при таймауте/ошибке основного (Task 154, приоритеты по Task 155): `calendar.kuzyak.in` (1, производственный календарь РФ) → `htmlweb.ru` (2) → `date.nager.at` v3 (3) → `date.nager.at` v2 (4). Парсер поддерживает форматы JSON массива, `holiday[]` и `holidays[]` (пробуются в том же порядке приоритетов).
- В `RussianHolidaysLoader` добавлена проверка `isNetworkAvailable()` через `ConnectivityManager` перед попыткой сетевой загрузки; при отсутствии сети праздники загружаются из локальной БД. При сетевой ошибке также выполняется `loadFromDatabase()` как фолбэк.
- Все бизнес-записи уже подготовлены к будущей синхронизации: имеют `UNID TEXT UNIQUE` и аудит-поля (`AuthorID/AuthorName`, `LastUpdatedByID/LastUpdatedBy`, `LastUpdatedDate`, `Revisions`).

## 1. Таблицы, подлежащие синхронизации (целевая схема)

| Таблица | Направление | Ключ сущности | Конфликт-поле |
|---|---|---|---|
| `CALPLAN` | обе стороны | `UNID` | `LastUpdatedDate` |
| `HISTORY` | обе стороны | `UNID` | `LastUpdatedDate` |
| `NOTEPLAN` | обе стороны | `UNID` | `LastUpdatedDate` |
| `HEALTHPLAN` | обе стороны | `UNID` | `LastUpdatedDate` |
| `CONTACTS` | обе стороны | `id`/`EntryID` | `DateModified` |
| `SMSCALPLAN` | обе стороны | `UNID` | `DateReceived` |
| `LIVETYPE` | на клиент (справочник) | `UNID` (у предустановок = Form из HEALTHPLAN) | — |
| `CALPARAM` | на сервер (Task 143, `SynchroCal`); обратная корректировка локально — только поле `SyncTime` | `id` | `SyncTime` |
| `HOLIDAYS` | на клиент (внешний API, уже реализовано) | (CountryCode, HolidayDate) | — |

## 2. Планируемая целевая схема (заготовка для реализации)

- Транспорт: REST/JSON (библиотека выбирается при реализации; текущий проект — Java + HttpURLConnection).
- Аутентификация: по `CALPARAM.Address / Name / Password` (поля уже есть в CALPARAM).
- Идентификация пользователя: `CALPARAM.Vedushii / VedushiiID` (= `ManageSQLDatabase.AuthorName / AuthorID`).
- Цикл обмена: выгрузка записей с `LastUpdatedDate` > метки последней синхронизации, затем загрузка чужих изменений; конфликты — по более новой `LastUpdatedDate` (last-write-wins), журнал правок — `Revisions`.
- Запись данных всегда через менеджеры из `ArchitectureLocalBackEnd.md`, чтобы аудит-поля заполнялись единообразно.
- Место для деталей (заполняется по мере реализации):

### 2.1. Реализовано (Task 143, SynchroCal)
- Класс: `SynchroCal` (`com.example.calendar4`); инициализируется из `ParamsActivity` значениями `editTextAddress / editTextName / editTextPassword`; запуск — кнопка `btnSync` «Синхронизовать» (`ParamsActivity.startSync`).
- Endpoint: адрес из `CALPARAM.Address` (без схемы добавляется `http://`); запрос POST, тело JSON; таймауты 30 с connect / 30 с read (увеличены с 10/15 в рамках Task 152); сеть — фоновый поток `ExecutorService`, callback — Handler main looper.
- Аутентификация: заголовок `Authorization: Basic base64(Name:Password)` (`android.util.Base64`, NO_WRAP).
- Формат запроса: `{"ContentType":"CalParamRecord","LastSyncDate":<CALPARAM.SyncTime|null>,"Updated":<текущее время "yyyy-MM-dd HH:mm:ss">,"Record":{id, Address, Name, Password, Vedushii, VedushiiID, StartPage, Button1Id..Button5Id, Height, Weight, Age, AttachFolder, DBName},"SyncQueue":[...]}` (null передаётся как JSON null).
- Формат ответа (ожидается): JSON `{"Status":"OK","Session":"<номер сессии>","acceptedqueueu":<N>}`; ключи статуса разыскиваются как `Status/Result/Confirmation`, сессии — `Session/SessionId/SessionID/session`; параметр `acceptedqueueu` — количество принятых сервером записей очереди; статус (если задан) должен быть OK/success/true/2xx; без номера сессии обмен считается неуспешным.
- Номер сессии: `SynchroCal.getSession()` (static, в памяти процесса; НЕ реализовано: персистентное хранение).
- Метка последней синхронизации: колонка `CALPARAM.SyncTime` (миграция DATABASE_VERSION 10→11, `upgradeToV11` + safety-net); после успешного обмена обновляется ТОЛЬКО она: `ManageSQLDatabase.updateCalParamSyncTime(id, время)` → `CalParamSQLManage.updateSyncTime`.
- **Task 206**: `SynchroListener.onSyncSuccess(session, message, acceptedCount)` — третий параметр `acceptedCount` содержит `acceptedqueueu` из ответа сервера (кол-во принятых сервером записей очереди). Значение сохраняется в `CALPARAM.SyncServerCount` через `ManageSQLDatabase.updateCalParamSyncServerCount(id, count)` и отображается на экране `ParamsActivity` под кнопкой синхронизации.
- Обработка ошибок: HTTP 401 — «Сервер отклонил имя/пароль»; прочие HTTP-коды и не-JSON ответ — ошибка; результат (успех/ошибка, сессия) через `SynchroCal.SynchroListener` → Toast в `ParamsActivity`.
- **Task 203 — SYNC_QUEUE выгрузка**: вместе с `CalParamRecord` отправляются все записи таблицы `SYNC_QUEUE`, отсортированные по `created_at` ASC (от более ранней к более поздней), пакетами по `QUEUE_BATCH_SIZE = 20` записей. Формат массива `SyncQueue`: элементы `{id, created_at, table_name, record_id, operation, delta_json}`. После успешной передачи пакета (HTTP 200) отправленные записи стираются из локальной таблицы `SYNC_QUEUE` (`ManageSQLDatabase.deleteSyncQueueRecords`). Контакты (`CONTACTS`) не передаются — персональные данные, требуют шифрования по закону РФ.
- **Task 203 — приём входящей QUEUE**: после выгрузки всей локальной очереди инициируется запрос на приём входящих изменений с сервера (изменения с других устройств того же ведущего). Р помещается в память (не в таблицу) как `Map<String, List<SyncQueueRecord>>`, сгруппированный по `table_name`. Из входящей очереди пропускаются контакты (`CONTACTS`). Слушатель `SynchroListener.onIncomingQueueReceived(Map)` получает карту для разбора по таблицам в цикле.
- **TrackSQLManage**: при каждом upsert в CALPLAN/HISTORY/NOTEPLAN/HEALTHPLAN/LIVETYPE/CONTACTS/SMSCALPLAN записывается дельта в таблицу SYNC_QUEUE (таблица `CREATE_TABLE_SYNC_QUEUE` из ConstantsSQLDb). Операции INSERT/UPDATE фиксируются с `table_name`, `record_id`, `operation`, `delta_json`. ID-поле не отслеживается при UPDATE. Если реальных изменений нет — запись в очередь не добавляется. Это инфраструктурная подготовка к дельта-выгрузке по `LastUpdatedDate` для следующих шагов синхронизации.
- Прочие таблицы (CALPLAN, HISTORY, NOTEPLAN, HEALTHPLAN, CONTACTS, SMSCALPLAN, LIVETYPE) — НЕ реализовано (следующие шаги: дельта-выгрузка по `LastUpdatedDate`, приём чужих изменений, конфликты last-write-wins).

### 2.2. Протоколы обмена по сущностям (Task 186)
- Общие принципы, транспорт, конверты запроса/ответа — `ArchitectureSyncProtocol.md`
- Контакты (CONTACTS) — `ArchitectureSyncContacts.md`
- Типы жизнедеятельности (LIVETYPE) — `ArchitectureSyncLivetype.md`
- Параметры (CALPARAM) — `ArchitectureSyncCalparam.md`
- Проекты/Заявки/Задачи + Ежедневные активности (CALPLAN+HEALTHPLAN) — `ArchitectureSyncCalplanHealthplan.md`
- SMS (SMSCALPLAN) — `ArchitectureSyncSms.md`
- История (HISTORY) — `ArchitectureSyncHistory.md`

Основные правила Task 186:
- Все записи имеют уникальный `UNID` (до 32 символов HEX, генерируется `ManageSQLDatabase.generateUNID32(String prefix)`).
- Удаление на сервере только мягкое (`IsDeleted = 1`, без физического удаления).
- Конфликты — last-write-wins по `LastUpdatedDate`. Обе записи сохраняются: у проигрывшей `ConflictUNID = <UNID выигравшей>`, `IsDeleted = 2`.
- Если Ведущий = "Etot phone" — контакт, CALPARAM, HEALTHPLAN, HISTORY, SMS не синхронизируются; сама запись Etot phone не синхронизируется.
- SMS выгружаются только где `FromID = VedushiiID` или `ToID = VedushiiID`.
- Транспорт: HTTPS + JSON через `HttpURLConnection`, аутентификация Basic.

## 3. Правила ведения файла (для ИИ)

1. После каждой задачи, добавившей/изменившей сетевой обмен, протокол, endpoint или правила конфликтов — ОБНОВИТЬ этот файл в том же сеансе.
2. Раздел 2 дополнять фактами (точные имена классов, URL, поля), а не намерениями; нереализованное держать помеченным «НЕ реализовано».
3. При реализации синхронизации таблицы из раздела 1 не переименовывать без обновления `ArchitectureLocalBackEnd.md` и `ArchitectureUI.md`.
