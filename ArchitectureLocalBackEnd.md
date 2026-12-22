# Архитектура Локального BackEnd (WG-Portal-Android-Java)

> Назначение файла: машиночитаемый реестр локальной схемы данных SQLite, менеджеров БД, record-классов и сервисов.
> Используется архитектором и ИИ-агентом. Обновлять после КАЖДОЙ задачи, затронувшей данные/БД (чек-лист в конце).
> Схема UI — в `ArchitectureUI.md`, синхронизация с сервером — в `ArchitectureServerSynkhro.md`.

## 0. Сводные факты (коротко для ИИ)

- Единственная локальная БД: SQLite, файл `WGPlanDatabase.db`.
- Класс доступа: `ManageSQLDatabase extends SQLiteOpenHelper`, singleton (`getInstance(Context)`), `DATABASE_VERSION = 16` (v11 — Task 143: колонка `CALPARAM.SyncTime`; v12 — Task 149: `HEALTHPLAN`/`LIVETYPE`.FoodWeight и .DrinkValue тип `REAL`; v13 — Task 173: колонка `HEALTHPLAN.Icon`; v14 — Task 194: CALPARAM.Button6Id; v15 — Task 194: HOLIDAYS.DayType + CONTACTS.UNID safety-net; v16 — Task 206: колонка `CALPARAM.SyncServerCount`). Task 146: статический геттер `getDatabaseVersion()` отдаёт текущую версию схемы для экрана «О Программе» (`AboutActivity`).
- Task 139: `ManageSQLDatabase` — фасад (схема/миграции + делегаты); CRUD каждой таблицы — в своём `*SQLManage` (`CalPlanSQLManage`, `CalParamSQLManage`, `ContactsSQLManage`, `HolidaysSQLManage`, а также прежние `HistorySQLManage`, `NoteRememSQLManage`, `HealthSQLManage`, `LivetypeSQLManage`, `SmsSQLManage`); экраны вызывают методы `ManageSQLDatabase` без изменений.
- Все DDL-строки собраны в `ConstantsSQLDb` (`CREATE_TABLE_*`, `INSERT_*`, `UPDATE_*`).
- Паттерн доступа: на таблицу — свой менеджер (`*SQLManage`) и свой record-класс (POJO, Serializable).
- Автор записи: статические `ManageSQLDatabase.AuthorName / AuthorID` (из CALPARAM: Vedushii/VedushiiID).
- Каждая бизнес-запись несёт: `UNID TEXT UNIQUE` (ключ будущей синхронизации) + аудит-поля `AuthorID/AuthorName`, `LastUpdatedByID/LastUpdatedBy/LastUpdatedDate`, `Revisions` (даты изменения подряд).
- Код совместим с Android 8.

## 1. Реестр таблиц

| Таблица | Назначение | Записей | Менеджер (java) | Record-класс | Основные экраны |
|---|---|---|---|---|---|
| `CALPLAN` | Проекты (Form=Project), Задачи (Task), Заявки (Request) | много | `ManageSQLDatabase` | `calPlanRecord` | MainActivity, ProjectsActivity, InputCalPlanActivity, TaskActivity |
| `HISTORY` | История (выделена из CALPLAN, Form=History) | много | `HistorySQLManage` | `calPlanRecord` | HistoryActivity, HistoryEditActivity |
| `NOTEPLAN` | Заметки (Form=Note) и Напоминания (Form=Remember) | много | `NoteRememSQLManage` | `calPlanRecord` | NoteActivity, RememberActivity |
| `HEALTHPLAN` | Здоровье (Form=HealthEat/HealthDrink/HealthSport и др.) | много | `HealthSQLManage` | `healthPlanRecord` | HealthActivity, HealthEditActivity + подклассы |
| `LIVETYPE` | Справочник «Типы жизнедеятельности» (категория, иконка, шагомер) | справочник | `LivetypeSQLManage` | `livetypeRecord` | LivetypeActivity, LivetypeEditActivity, кнопки MainActivity |
| `CLASSIFICATOR` | Справочники (IDS, CATEGORY, SONAME); категории: SYSTEMSPLAN и др. | справочник | `ManageSQLDatabase` | — (строки INSERT_CLASSIFICATOR) | Выпадающие списки карточек |
| `CALPARAM` | Параметры приложения (1 запись) | 1 | `ManageSQLDatabase` (`getCalParam`) | `CalParamRecord` | ParamsActivity |
| `HOLIDAYS` | Праздники/отклонения производственного календаря (CountryCode, HolidayDate, HolidayName, DayType; UNIQUE(CountryCode,HolidayDate)). DayType: HOLIDAY=нерабочий, WORKDAY=перенос(рабочий), SHORTDAY=сокращённый. Стандартные сб/вс не хранятся. | справочник | `ManageSQLDatabase` | `holidayRecord` | RussianCalendarView |
| `CONTACTS` | Контакты | много | `ManageSQLDatabase` | `ContactRecord` | ContactsActivity, EditContactActivity |
| `SMSCALPLAN` | СМС (Type=Incoming/Outgoing/Draft) | много | `SmsSQLManage` | `smsRecord` | SmsActivity, SmsChatActivity, SmsViewActivity |
| `SYNC_QUEUE` | Очередь изменений для синхронизации (created_at, table_name, record_id, operation, delta_json) | много | `ManageSQLDatabase` (getSyncQueueRecords / deleteSyncQueueRecords / getRecCount(String tableName)) | `SyncQueueRecord` | ParamsActivity (через SynchroCal) |

## 2. Ключевые поля CALPARAM (1 запись)

`Address, Name, Password, Vedushii, VedushiiID, StartPage` (стартовая страница),
`Button1Id..Button5Id` (id записей LIVETYPE для быстрых кнопок MainActivity: по умолчанию Шагомер/Бургер/Кофе/Авария/Гулянка),
`Height, Weight, Age` (рост/вес/возраст), `AttachFolder` (папка вложений, умолч. `Attachments`), `DBName`,
`SyncTime` (время последней синхронизации, Task 143 — обновляется только после успешного обмена через `SynchroCal`), `SyncServerCount` (Task 206 — кол-во изменений, которое последний раз прислал сервер, обновляется после успешной синхронизации).

## 3. Менеджеры БД (java)

| Класс | Таблица | Основные методы |
|---|---|---|
| `ManageSQLDatabase` | Схема/миграции всех таблиц (DDL — только в `ConstantsSQLDb`) + фасад к пер-табличным менеджерам (Task 139) | singleton `getInstance`, `onCreate`/`onUpgrade` (+ safety-net колонок, Task 34), `upsertCalPlan` (маршрутизация по Form), `deleteCalPlanRecord`, `getDayRecords`, `getCalPlanHistory`, `execSelectArrMap`, `generateUNID32(String prefix)` (Task 185: UNID до 32 символов с опциональным префиксом); прежние методы CALPLAN/CALPARAM/CONTACTS/HOLIDAYS сохранены как делегаты; **Task 203**: `getSyncQueueRecords()` (все записи SYNC_QUEUE, сортировка `created_at` ASC), `deleteSyncQueueRecords(List<Integer> ids)` (удаление отправленных записей после выгрузки); **Task 206**: `updateCalParamSyncServerCount(Integer, Integer)`; **Task 208**: `getRecCount(String tableName)` — универсальный подсчёт записей в любой таблице SQLite по имени (заменяет неэффективный `getSyncQueueRecords().size()` для SYNC_QUEUE) |
| `CalPlanSQLManage` | CALPLAN (Project/Task/Request) | `upsert`, `delete`, `getByDate` (диапазон StartDate..EndDate, Task 38), `getByForm`, `getProjectsTasks` (Все/Рабочие), `getTasksByProject`, `getProjectsByRequestName` |
| `CalParamSQLManage` | CALPARAM | `get` (умолчания Height/Weight/Age/AttachFolder/DBName, Tasks 54/100), `upsert`, `updateSyncTime` (Task 143: корректировка только поля SyncTime), `updateSyncServerCount` (Task 206: корректировка только поля SyncServerCount) |
| `ContactsSQLManage` | CONTACTS | `getContactById`/`getContactByPhone`/`getContactBySurnameFirstName`, `upsertContact` (+ запись в HISTORY «Добавление/Изменение»), `deleteContact` (снимок в HISTORY), `getContacts` |
| `HolidaysSQLManage` | HOLIDAYS | `getHolidays`, `upsertHolidays`, `deleteHolidays` (Task 196: очистка производственного календаря за год), `needsHolidayUpdate` |
| `HistorySQLManage` | HISTORY | upsert / delete / getById / выборка по дате (record = calPlanRecord, сортировка `Okdate DESC, id DESC` — сверху самая поздняя) |
| `NoteRememSQLManage` | NOTEPLAN | `upsertNote`, `deleteNote`, `getNoteById`, `getNotesByDate` |
| `HealthSQLManage` | HEALTHPLAN | upsert / delete / getById / выборка по дате (record = healthPlanRecord) |
| `LivetypeSQLManage` | LIVETYPE | upsert / delete / getById / getByUNID / выборка `Name COLLATE NOCASE` |
| `TrackSQLManage` | `SYNC_QUEUE` | `saveAndTrackDiff(db, tableName, idColumn, recordId, newValues)` — при каждом upsert в CALPLAN/HISTORY/NOTEPLAN/HEALTHPLAN/LIVETYPE/CONTACTS/SMSCALPLAN пишет дельту в SYNC_QUEUE (таблица CREATE_TABLE_SYNC_QUEUE из ConstantsSQLDb). ID-поле не отслеживается при UPDATE. Если изменений нет — запись в очередь не добавляется. |
| `SmsSQLManage` | SMSCALPLAN | папки СМС: Все/Входящие (Incoming)/Исходящие (Outgoing)/Корзина (без FromID и ToID) |

`ManageSQLDatabase.onCreate`: создаёт все таблицы (`ConstantsSQLDb.CREATE_TABLE_*`), заполняет `INSERT_CLASSIFICATOR`, предустановки LIVETYPE (id 1..9, UNID = Form + "_" + zero-padded ID, итого 32 символа HEX; Icon у предустановок пустой — подтягивается по умолчанию на основании Form), CALPARAM.
`onUpgrade`: дозаполнение через `UPDATE_LIVETYPE_ICONS` (пустой массив — иконки предустановок не перезаписываются), `UPDATE_LIVETYPE_DEFAULTS` и др. (без DROP — данные сохраняются). Статический метод `ManageSQLDatabase.generateUNID(SQLiteDatabase)` генерирует уникальный 32-символьный HEX-UNID с проверкой на коллизию в LIVETYPE.

## 4. Record-классы

| Класс | Таблица | Примечание |
|---|---|---|
| `calPlanRecord` | CALPLAN / HISTORY / NOTEPLAN | общий record; поле `Form` различает Project/Task/Request/History/Note/Remember |
| `healthPlanRecord` | HEALTHPLAN | поля органов/состояний (Head, Eyes, ..., Skin), Steps, FoodWeight (Double, Task 149), DrinkValue (Double, Task 149), Kallory, `Icon` (имя drawable из LIVETYPE, Task 173) |
| `livetypeRecord` | LIVETYPE | Name, Category, Icon, Form, StepCounter |
| `CalParamRecord` | CALPARAM | параметры приложения |
| `ContactRecord` | CONTACTS | Surname, FirstName, Patronymic, Phone, Phone2, Email, BirthDate, HomeAddress, EntryID, **UNID** ("Etot phone_" + до 32 HEX, не отправляется на сервер) |
| `holidayRecord` | HOLIDAYS | CountryCode, HolidayDate, HolidayName, HolidayType (HOLIDAY/WORKDAY/SHORTDAY) |
| `smsRecord` | SMSCALPLAN | Type, FromID/FromName, ToID/ToName, Subject, Body, Status, DateReceived; `DisplayType` — вычисляемое дисплейное поле типа (Incoming/Outgoing по позиции Ведущего), в SQL не хранится |

## 5. Сервисы и вспомогательные классы

| Класс | Роль |
|---|---|
| `TrackSQLManage` | Пишет дельту изменений в таблицу SYNC_QUEUE при upsert в CALPLAN/HISTORY/NOTEPLAN/HEALTHPLAN/LIVETYPE/CONTACTS/SMSCALPLAN (используется всеми *SQLManage менеджерами) |
| `Pedometer` | Реальный шагомер, разрешение ACTIVITY_RECOGNITION (Android 10+); запись Steps в HEALTHPLAN |
| `RussianHolidaysFetcher` | Загрузка производственного календаря по HTTP (`HttpURLConnection`) в таблицу HOLIDAYS; Task 144: с 1 сентября — текущий и следующий год (`fetchHolidaysForYears`, список лет `yearsToFetch()`). Task 197: разделено на 2 метода — `fetchIsdayoffYear(year, listener)` для API_ISDAYOFF_YEAR (обрабатывает ошибки «101», «199») и `fetchHtmlwebList(year, listener)` для API_HTMLWEB_LIST (JSONObject с ключами «0», «1», …, «limit», поле `type`: 1=HOLIDAY, 2=SHORTDAY, 4=WORKDAY); универсальный `fetchHolidaysForYear(year, listener)` пробует isdayoff.ru, при ошибке — htmlweb.ru. Возвращает `Map<yyyy-MM-dd, тип>` где тип = HOLIDAY/WORKDAY/SHORTDAY. Таймауты 30 с connect / 30 с read. |
| `RussianHolidaysLoader` | Управляет производственным календарем: статический кэш `holidaysCache` (`Map<yyyy-MM-dd, тип>`), загрузка для любого года (`ensureYearLoaded`, `getHolidaysForYear`), гарантированная загрузка текущего года с одной повторной попыткой за запуск (`ensureCurrentYearLoaded`, Task 167), сохранение в БД через `HolidaysSQLManage` |
| `SynchroCal` | Task 143: обмен с сервером (POST JSON, Basic-авторизация): отправка CalParamRecord, получение подтверждения и номера сессии, корректировка CALPARAM.SyncTime; детали — в `ArchitectureServerSynkhro.md` |
| `WGPortalApp` | Application (`android:name` в манифесте); ставит `HardcoreCrashHandler` в `onCreate` до любых экранов (Task 134) |
| `AttachmentStore` | Хранение файлов вложений `InfoFieldView` (папка CALPARAM.AttachFolder) |
| `AndroidVersions` | Task 150: статическое соответствие API level → название версии Android (`API_TO_VERSION`, включая Wear/смартчасы), методы `versionName(api)` и `allEntries()` (отсортированный массив «Api X — Название»); используется в `AboutActivity` (допустимая/текущая версия и диалог полного списка) |
| `HardcoreCrashHandler` | Перехват UncaughtException всех потоков (ставится в `WGPortalApp.onCreate`, Task 134); сохранение стека и запуск `CrashActivity` при ошибке на любом Activity |
| `SmsDefaultsSeeder` | Сидирование 2 тестовых СМС в SMSCALPLAN при создании/миграции БД (Task 106/112/121; Task 139 — вынесен из ManageSQLDatabase) |
| `ConstantsSQLDb` | Все DDL/INSERT/UPDATE-строки схемы (единственное место изменения схемы) |
| `SQLNullHelper` | Унифицированная обработка `null` при сохранении в `ContentValues`: текстовые поля `null → ""`, числовые `null → 0`/`0.0`. Используется во всех `*SQLManage` менеджерах вместо `if (x != null) values.put(...)`, чтобы `db.update()` реально обнулял колонку при стирании значения через интерфейс. |

## 6. Правила ведения файла (для ИИ)

1. После каждой задачи, изменившей схему (новая таблица/поле/миграция), менеджер или record — ОБНОВИТЬ этот файл в том же сеансе.
2. Новую таблицу добавлять одновременно: DDL в `ConstantsSQLDb` + создание в `ManageSQLDatabase.onCreate` (+ onUpgrade) + строка в реестре раздела 1.
3. Изменение `DATABASE_VERSION` обязательно сопровождать миграцией в `onUpgrade` без потери данных.
4. При изменении таблицы указывать, какие экраны (UI) её используют — синхронно править `ArchitectureUI.md`.
5. Всё, что касается обмена с сервером, — в `ArchitectureServerSynkhro.md`.
6. При сохранении (`upsert`/`insert`) в любом `*SQLManage`: текстовые поля `null → ""`, числовые `Integer null → 0`, `Double null → 0.0` через `SQLNullHelper.putText/putInt/putDouble`. Не полагаться на `if (x != null) values.put(...)` — иначе `db.update()` не обнулит колонку и старое значение застрянет в SQLite.
