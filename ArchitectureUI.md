# Архитектура UI (WG-Portal-Android-Java)

> Назначение файла: единый машиночитаемый реестр экранов, контролов и правил UI проекта.
> Файл используется и человеком (архитектором), и ИИ-агентом. Правила работы с файлом — в конце.
> Обновлять после КАЖДОЙ выполненной задачи, затронувшей UI (чек-лист в конце).

## 0. Сводные факты (коротко для ИИ)

- Пакет: `com.example.calendar4` (код в `app/src/main/java/com/example/calendar4/`).
- Тема приложения: `@style/Theme.AppCompat` (см. `app/src/main/AndroidManifest.xml`).
- Все экраны — `Activity` (Fragment в проекте НЕ используются).
- Экраны наследуются от `BaseScreenActivity` (кроме `CrashActivity`).
- Единое меню на всех экранах: `BaseScreenActivity` надувает `res/menu/main_menu.xml`.
- Перехват падений: `WGPortalApp` (Application, манифест `android:name`) ставит `HardcoreCrashHandler` — `CrashActivity` показывается при любой необработанной ошибке на любом Activity и в любом потоке (Task 134).
- Layout-ы экранов: `app/src/main/res/layout/activity_*.xml`.
- Стиль заголовка: сверху заголовок, центрован влево; в той же строке ImageButton-кнопки, центрованы вправо.
- Минимальная совместимость: Android 8 (API 26).

## 1. Базовые классы экранов

| Класс | Наследование | Роль |
|---|---|---|
| `BaseScreenActivity` | `AppCompatActivity` | Единый ActionBar с титлом и меню `main_menu.xml`; обработка пунктов меню (`onOptionsItemSelected`). Все обычные экраны наследуются отсюда. |
| `BaseCalPlanEditActivity` | `BaseScreenActivity` | Абстрактная карточка редактирования записей CALPLAN/HISTORY/NOTEPLAN/HEALTHPLAN. Подклассы переопределяют `getFormType()` и набор показываемых полей (`showStatus()`, `showMainSystem()`, `showPriority()`, `showStartDate()`, `getStartDateLabel()` и т.п.). |
| `MainActivity` | `BaseScreenActivity` | Главный экран (LAUNCHER); меню `main_menu.xml` наследуется из `BaseScreenActivity` (Task 133). |
| `CrashActivity` | `android.app.Activity` | Экран отображения перехваченного краша (запускается `HardcoreCrashHandler`). |

### Константы `BaseCalPlanEditActivity`
- `FORM_VALUES = {Project, Note, Remember, Task, History, HealthEat, HealthDrink, HealthSport, HealthStress, HealthJoy}`.
- `PROJECT_FORM_VALUES = {Project, Task, Request}` (+ extra `EXTRA_PROJECTS_FORM_MODE`, `EXTRA_PRESELECT_FORM`); подписи `PROJECT_FORM_LABELS = {Проект, Задача, Заявка на проект}`.
- `STATUS_LABELS/IDS`: Черновик/Draft, В работе/Inwork, Тестирование/Intest, Выполнено/Done, Отменено/Canceled, Отложено/Hold.
- `MAIN_SYSTEMS`: Lotus(HCL), VBA, Java, JavaScriptServer, JavaScript, SQL, Busines, ArtDesign, Combo.
- Формат дат: `dd.MM.yyyy`, с временем: `dd.MM.yyyy HH:mm:ss`.
- Числовые поля карточек Health (Голова..Каллории) и органов Livetype: ввод целых чисел со знаком (Task 128).

## 2. Реестр экранов

| # | Класс | Layout | Название экрана | Тип | Локальный Backend (таблица / менеджер) |
|---|---|---|---|---|---|
| 1 | `MainActivity` | `activity_main.xml` | «Календарный план» | Список + календарь | CALPLAN, HISTORY, NOTEPLAN, HEALTHPLAN / `ManageSQLDatabase` |
| 2 | `ParamsActivity` | `activity_params.xml` | «Параметры» | Настройки, 1 запись; кнопка `btnSync` «Синхронизовать» + строка «Накоплено изменений - N» (Task 143/206: обмен CalParamRecord с сервером через `SynchroCal`, счётчик SYNC_QUEUE через `getRecCount("SYNC_QUEUE")`, обновляется динамически при показе экрана); под кнопкой: «Прислано изменений сервером - N» (CALPARAM.SyncServerCount, Task 206) и «Дата последней синхронизации: …» (CALPARAM.SyncTime, Task 143/206); кнопка `btnUpdateCalendar` «Обновить Календарь» (Task 196: диалог года, очистка HOLIDAYS за год, пересчет производственного календаря через `RussianHolidaysFetcher`); кнопка `btnClearTable` «Очистить в БД таблицу…» (Task 201: диалог выбора SQLite-таблицы с количеством записей в скобках у каждого пункта, подтверждение «Удалить все данные из таблицы X (N записей)?», физическое `DELETE FROM` всех записей) | CALPARAM / `ManageSQLDatabase` (`CalParamRecord`) |
| 3 | `ContactsActivity` | `activity_contacts.xml` | «Контакты» | Список + фильтр по набору букв | CONTACTS / `ManageSQLDatabase` |
| 4 | `EditContactActivity` | `activity_editcontact.xml` | Карточка контакта | Редактирование | CONTACTS / `ManageSQLDatabase` |
| 5 | `ProjectsActivity` | `activity_projects.xml` | Универсальный экран списков (Task 138, объединил ProjectTasksActivity): «Проекты\Все» / «Проекты\Рабочие» (extra `EXTRA_WORK_MODE`), «Для проекта: <имя>» / «Для заявки: <имя>» (extras `sourceForm`/`sourceUnid`/`sourceName`; фабрики `allIntent`/`projectIntent`/`requestIntent`/`linkedIntent`) | Список + поиск от 3 символов + добавление по режиму | CALPLAN / `ManageSQLDatabase` |
| 6 | `InputCalPlanActivity` | `activity_input_cal_plan.xml` | Карточка Проекта/Заявки (кнопка «Переделать» `btnRework`: Заявка→Проект/Задача, Проект→Задача/Заявка) | Редактирование | CALPLAN / `ManageSQLDatabase` |
| 7 | `TaskActivity` | `activity_input_cal_plan.xml` | Карточка Задачи (кнопка «Переделать» `btnRework`: Задача→Проект/Заявку) | Редактирование | CALPLAN / `ManageSQLDatabase` |
| 8 | `NoteActivity` | `activity_input_cal_plan.xml` | Карточка Заметки | Редактирование | NOTEPLAN / `NoteRememSQLManage` |
| 9 | `RememberActivity` | `activity_input_cal_plan.xml` | Карточка Напоминания | Редактирование | NOTEPLAN / `NoteRememSQLManage` |
| 10 | `HistoryActivity` | `activity_history.xml` | «<дата> История»; 3 строки в списке: название / дата создания со временем / текст, сверху самая поздняя (Task 129) | Список | HISTORY / `HistorySQLManage` |
| 11 | `HistoryEditActivity` | `activity_input_cal_plan.xml` | Карточка Истории | Редактирование | HISTORY / `HistorySQLManage` |
| 12 | `HealthActivity` | `activity_health.xml` | «<дата> Health» + кнопка Add | Список; Task 186: btnNew — диалог выбора по именам записей справочника LIVETYPE (почти все значения); новая Health-запись копируется из выбранной livetypeRecord через `HealthOperations` (тот же механизм, что у кнопок `MainQuickButtons`); Task 145: 2-я строка — время записи (Okdate/StartDate, `dd.MM.yyyy HH:mm:ss`), 3-я — Info/Comment. Task 149: между `editTextHealthFilter` и `listViewHealth` строка `textViewHealthTotal` — «Итог: Xкг, Yл, Zкалл» (сумма веса еды FoodWeight, объёма питья DrinkValue, калорий Kallory за весь день, без учёта фильтра; пусто = 0, дробные — до 2 знаков). Кнопка `btnManGraph` (иконка `ic_manschema`) открывает `HealthManDiagramActivity`. | HEALTHPLAN / `HealthSQLManage` |
| 28 | `HealthManDiagramActivity` | `activity_health_man_diagram.xml` | «<дата> Схема здоровья»; титл программы «Календарный план» | Полноэкранная картинка `ic_manschema` (Task 195: вектор, `android:name="head"` — зона головы); строка `textViewHealthTotal` — «Итог: Xкг, Yл, Zкалл»; кнопка `btnBack` (крестик) закрывает экран. Нет поля поиска. Тап по картинке показывает сумму поля `Head` за день (Toast). | HEALTHPLAN / `HealthSQLManage` (только чтение) |
| 13 | `HealthEditActivity` | `activity_input_cal_plan.xml` | Карточка Health | Редактирование | HEALTHPLAN / `HealthSQLManage` |
| 14 | `HealthEatActivity` | `activity_input_cal_plan.xml` | Карточка Еды | Редактирование | HEALTHPLAN / `HealthSQLManage` |
| 15 | `HealthDrinkActivity` | `activity_input_cal_plan.xml` | Карточка Гидратации | Редактирование | HEALTHPLAN / `HealthSQLManage` |
| 16 | `HealthSportActivity` | `activity_input_cal_plan.xml` | Карточка Физ. активности (шагомер) | Редактирование | HEALTHPLAN / `HealthSQLManage` |
| 17 | `LivetypeActivity` | `activity_livetype.xml` | «Типы жизнедеятельности» | Список | LIVETYPE / `LivetypeSQLManage` |
| 18 | `LivetypeEditActivity` | `activity_livetype_edit.xml` | Карточка Типа жизнедеятельности | Редактирование | LIVETYPE / `LivetypeSQLManage` | Task 184: поле «Иконка» — кнопка, открывающая `AlertDialog` со списком доступных drawable-ресурсов (вместо `EditText`). Task 200: в `ICON_CANDIDATES` добавлены `ic_cheburek`, `ic_kw_water` — новые иконки из `res/drawable` теперь отображаются в диалоге выбора иконки. |
| 19 | `SmsActivity` | `activity_sms.xml` | «СМС\Все / Входящие / Исходящие / Корзина» (extra `EXTRA_SMS_FOLDER`) | Список сообщений | SMSCALPLAN / `SmsSQLManage` |
| 20 | `SmsChatActivity` | `activity_smschat.xml` | «СМС-чат Ведущий<->Контакт» (extra `contactId`) | Чат | SMSCALPLAN / `SmsSQLManage` |
| 21 | `SmsViewActivity` | `activity_smsview.xml` | «СМС от/для <Контакт>» (тип — вычисляемый `DisplayType` по позиции Ведущего, Task 130) | Просмотр (только чтение) | SMSCALPLAN / `SmsSQLManage` |
| 22 | `CrashActivity` | `activity_crash.xml` | Отчёт о сбое | Диагностика | — | Task 178: кнопка «Копировать» рядом с «Перезапустить» копирует текст ошибки в буфер обмена; кнопка «Закрыть приложение» — отдельным рядом, ImageButton 32dp с крестиком `ic_cancel_gray` (как `btnBack` на других экранах) |
| 23 | — | — | Task 138: бывший `ProjectTasksActivity` (`activity_project_tasks.xml`) объединён с `ProjectsActivity` (режимы «Для проекта:/Для заявки:», layout `activity_projects.xml`) | — | CALPLAN / `ManageSQLDatabase` |
| 24 | `AboutActivity` | `activity_about.xml` | «О Программе» (Task 146): допустимая версия Android + текущая `DATABASE_VERSION` (`ManageSQLDatabase.getDatabaseVersion()`), кнопка назад крестиком. Task 150/151: `textAndroidVersion` = «Допустимая версия Android не ниже: <версия> (Api <MIN_ANDROID_API>)»; ниже строка `textCurrentAndroidVersion` = «Текущая версия Android: <версия> (Api <curApiVer>)» (соответствие API→версия из `AndroidVersions.API_TO_VERSION`, включая смартчасы); кнопка диалога показывает полное соответствие API↔версия | Информация | `ManageSQLDatabase` (версия), `AndroidVersions` | Task 177: кнопка «Копировать» копирует в буфер строку «Версия Android <версия>(Api <api>), Database_Version: <версия БД» |
| 25 | `HelpActivity` | `activity_help.xml` | «Help Справочник» (Task 147): список экранов с руководством. Нажатие на элемент списка открывает `SpotlightActivity` с руководством для этого экрана (EXTRA_HELP_TEXT = имя класса Activity, как кнопка Help в `BaseScreenActivity`). Список: Календарный план, Контакты, Редактирование контакта, Калькулятор, Типы жизнедеятельности, Редактирование типа жизнедеятельности, Здоровье, Питание (Здоровье), Питьё (Здоровье), Спорт (Здоровье), Задача, Проекты и задачи, СМС, СМС Чат, СМС Просмотр, Параметры, История, Просмотр события истории, Синхронизация | Список с кликом | — (без SQL) |
| 26 | `SpotlightActivity` | `activity_spotlight.xml` | «Подсказка» (Task 148/148a): контекстная подсказка по кнопке Help; текстовое поле сути экрана (extra `help_text` из будущего «Help Справочника») + 3 кнопки 32dp*32dp (назад/вперёд/закрыть) | Подсказка | — |
| 27 | `SynchroActivity` | `activity_synchro.xml` | «Синхронизация» (Task 193: раздел Help про синхронизацию, заглушка) | Информация | — |

Все экраны зарегистрированы в `app/src/main/AndroidManifest.xml` (LAUNCHER — только `MainActivity`).

### Экран `MainActivity` (зоны)
1. Календарь: нестандартный `RussianCalendarView` (id `calendarView1`), выбор даты обновляет список.
2. Кнопки управления (в т.ч. быстрые кнопки LIVETYPE Button1..Button5 из CALPARAM: Шагомер/Бургер/Кофе и т.д.; Task 139: обработка кнопок и иконок — в хелпере `MainQuickButtons`, загрузка производственного календаря — в `RussianHolidaysLoader`; Task 144: с 1 сентября — догрузка нерабочих дней следующего года; Task 166: календарь загружается для любого отображаемого года; Task 167: повторная попытка загрузки текущего года 1 раз за запуск приложения).
3. Список (id `listView1`) записей за выбранную дату. Сортировка (Task 174): первыми Заметки (Form=Note), затем Уведомления (Form=Remember), затем Задачи (Form=Task), затем Проекты (Form=Project), затем Заявки (Form=Request); внутри каждой группы — по статусу (В работе → Тестирование → Выполнено, прочие в конце), а внутри одного статуса — по названию по алфавиту (Task 188). Групповые заголовки не рисуются.

### Шаблон заголовка экрана (единый стиль)
- Сверху заголовок, центрован влево, в той же строке ImageButton-кнопки (Add, Back и др.), центрованы вправо.
- Под заголовком (для списков): строка фильтра/поиска, затем список.

## 3. Иерархия классов Activity

```
AppCompatActivity
+-- BaseScreenActivity                      (меню main_menu.xml для всех наследников)
|   +-- MainActivity                        (LAUNCHER, меню из BaseScreenActivity, Task 133;
|   |                                        ManageSQLDatabase, RussianCalendarView,
|   |                                        RussianHolidaysFetcher, RussianHolidaysLoader, Pedometer,
|   |                                        MessageListItem, InfoFieldView, StatusIconFactory,
|   |                                        MainQuickButtons, CalParamRecord, ContactRecord, calPlanRecord)
|   +-- BaseCalPlanEditActivity             (карточка записи, layout activity_input_cal_plan.xml;
|   |   |                                    ManageSQLDatabase, CalPlanHealthNumbers, InfoFieldView,
|   |   |                                    Pedometer, DateFieldView, ContactRecord, calPlanRecord,
|   |   |                                    CalPlanCardMapper)
|   |   +-- InputCalPlanActivity            (Form=Project/Request)
|   |   +-- TaskActivity                    (Form=Task)
|   |   +-- NoteActivity                    (Form=Note, таблица NOTEPLAN)
|   |   +-- RememberActivity                (Form=Remember, таблица NOTEPLAN)
|   |   +-- HistoryEditActivity             (таблица HISTORY)
|   |   +-- HealthEditActivity              (таблица HEALTHPLAN)
|   |       +-- HealthEatActivity           (Form=HealthEat)
|   |       +-- HealthDrinkActivity         (Form=HealthDrink)
|   |       +-- HealthSportActivity         (Form=HealthSport)
|   +-- ContactsActivity                    (Список Справочник Контактов, привязанных к Параметры\Ведущий;
|   |                                        ManageSQLDatabase, MessageListItem, ContactRecord,
|   |                                        CalParamRecord)
|   +-- EditContactActivity                 (Карточка редактирования контакта;
|   |                                        InfoFieldView, ManageSQLDatabase, PhoneFieldView,
|   |                                        DateFieldView, ContactRecord)
|   +-- ProjectsActivity                    (Список Проектов;
|   |                                        MessageListItem, StatusIconFactory, InfoFieldView,
|   |                                        ManageSQLDatabase, CalParamRecord, calPlanRecord)
|   +-- HistoryActivity                     (Список активностей за день;
|   |                                        InfoFieldView, MessageListItem, ManageSQLDatabase,
|   |                                        HistorySQLManage, calPlanRecord)
|   +-- HealthActivity                      (Список HEALTHPLAN за день, HealthOperations;
|   |                                        ManageSQLDatabase, MessageListItem, InfoFieldView,
|   |                                        HealthSQLManage, LivetypeSQLManage, calPlanRecord,
|   |                                        healthPlanRecord, livetypeRecord)
|   |   +-- HealthManDiagramActivity        (полноэкранная схема здоровья ic_manschema, строка Итог, тап по голове — сумма Head за день;
|   |   |                                    ManageSQLDatabase, HealthSQLManage, healthPlanRecord)
|   +-- LivetypeActivity                    (Список шаблонных активностей по HEALTH;
|   |                                        ManageSQLDatabase, MessageListItem, LivetypeSQLManage,
|   |                                        livetypeRecord)
|   +-- LivetypeEditActivity                (Карточка редактирования шаблонных активностей по HEALTH;
|   |                                        ManageSQLDatabase, LivetypeSQLManage, ContactRecord,
|   |                                        livetypeRecord)
|   +-- ParamsActivity                      (Параметры;
|   |                                        ManageSQLDatabase, CalParamRecord, LivetypeSQLManage,
|   |                                        livetypeRecord, ContactRecord, SynchroCal)
|   +-- SmsActivity                         (Список СМС по папкам Все/Входящие/Исходящие/Корзина;)
|   |                                        ManageSQLDatabase, MessageListItem, SmsSQLManage,
|   |                                        CalParamRecord, smsRecord)
|   +-- SmsChatActivity                     (СМС-чат с Контактом/Ведущим;
|   |                                        ManageSQLDatabase, MessageListItem, SmsSQLManage,
|   |                                        CalParamRecord, ContactRecord, smsRecord)
|   +-- SmsViewActivity                     (Просмотр одной СМС, только чтение;
|   |                                        ManageSQLDatabase, CalParamRecord, smsRecord)
|   +-- CaclActivity                        (калькулятор, layout activity_calc.xml, Task 142)
+-- AboutActivity                           («О Программе», версия Android/БД, Task 146;
|                                            AndroidVersions, ManageSQLDatabase)
+-- HelpActivity                            («Help Справочник», заглушка списка, Task 147)
+-- SpotlightActivity                       (контекстная подсказка экрана, Task 148;
|                                            HelpConstants)
CrashActivity (extends android.app.Activity, singleTask)
```

## 4. Меню и карта навигации

Единое меню `res/menu/main_menu.xml` (в каждом экране через `BaseScreenActivity`; обработка в `BaseScreenActivity.onOptionsItemSelected`):

| Пункт меню (id) | Название | Переход / поведение |
|---|---|---|
| `calendar` | Календарь | `MainActivity` — вызов/возврат к первому экрану (`FLAG_ACTIVITY_CLEAR_TOP` + `FLAG_ACTIVITY_SINGLE_TOP`) (Task 135) |
| `contacts` | Контакты | `ContactsActivity` |
| `calculator` | Калькулятор | `CaclActivity` (layout `activity_calc.xml`, Task 142) |
| `livetype` | Типы жизнедеятельности | `LivetypeActivity` |
| `projects_all` | Проекты\Все | `ProjectsActivity` (без extra) |
| `projects_work` | Проекты\Рабочие | `ProjectsActivity` + `EXTRA_WORK_MODE=true` |
| `sms_all` | СМС\Все | `SmsActivity` + `EXTRA_SMS_FOLDER=FOLDER_ALL` |
| `sms_income` | СМС\Входящие | `SmsActivity` + `FOLDER_INCOME` |
| `sms_outcome` | СМС\Исходящие | `SmsActivity` + `FOLDER_OUTCOME` |
| `sms_trash` | СМС\Корзина | `SmsActivity` + `FOLDER_TRASH` |
| `action_help` | Help (кнопка ActionBar, `showAsAction=always`, иконка `ic_help`) | `SpotlightActivity` (Task 148) |
| `help_book` | Help Справочник | `HelpActivity` (Task 147) |
| `parametrs` | Параметры | `ParamsActivity` |
| `about` | О Программе | `AboutActivity` (Task 146) |

### Программные переходы (основные)
- `MainActivity` — карточки записей через `ActivityResultLauncher` (современный Activity Result API, старый `startActivityForResult` не используется): результат `calPlanRecord` сохраняется `owerDb.upsertCalPlan(record)`.
- `ContactsActivity` -> `EditContactActivity` (редактирование контакта).
- `ProjectsActivity` — по Form записи: `Task` -> `TaskActivity`, иначе -> `InputCalPlanActivity`.
- Карточки Проекта/Заявки (`BaseCalPlanEditActivity`, кнопка «Список задач») -> `ProjectsActivity.linkedIntent` в режимах «Для проекта:/Для заявки:» (Task 138).
- `SmsActivity` -> `SmsChatActivity` (extra `contactId`) / `SmsViewActivity` (extra `smsRecord`).
- `CrashActivity` запускается из `HardcoreCrashHandler` (перехват UncaughtException всех потоков). Обработчик ставится в `WGPortalApp.onCreate` (Application, Task 134) — `CrashActivity` показывается при любой необработанной ошибке на любом Activity, включая падения до `onCreate` экранов и рестарт процесса в другое Activity.
- Пункт меню `calendar` (в любом экране через `BaseScreenActivity`) — переход/возврат к первому `MainActivity` (Task 135).
- Вложения `InfoFieldView` открываются через `FileProvider` (authority `${applicationId}.fileprovider`, пути `res/xml/file_paths.xml`).

## 5. Нестандартные контролы (custom views)

| Класс | Наследование | Назначение | Использование |
|---|---|---|---|
| `RussianCalendarView` | `ConstraintLayout` | Нестандартный российский календарь (GridView + `CalendarAdapter`, производственный календарь РФ через `RussianHolidaysLoader` в таблицу HOLIDAYS). Отображение: нерабочие праздники (HOLIDAY) — розовый фон; сокращённые рабочие дни (SHORTDAY) — розовая рамочка + закрашенный угол в правом нижнем углу; рабочие переносы (WORKDAY) — обычный рабочий день с белым текстом. Стандартные сб/вс — розовый фон, красный текст. 5-дневная неделя по умолчанию. Загружает календарь для отображаемого года при смене месяца/года. При выборе сокращённого дня синяя рамочка активности рисуется поверх розовой рамочки дня (LayerDrawable). | `MainActivity` (id `calendarView1`), layout `russian_calendar_view.xml`, callback `setOnDateSelectedListener` |
| `DateFieldView` | `LinearLayout` | Поле выбора даты с маской `__.__.____` | Карточки редактирования |
| `PhoneFieldView` | `LinearLayout` | Поле телефона, до 10 цифр, маска-заполнитель `•` | `EditContactActivity` |
| `InfoFieldView` | `LinearLayout` | Блок описания с вложениями и таблицами (файлы в папке CALPARAM.AttachFolder, раскрытие/сворачивание, RecyclerView блоков); строка под текст есть сразу при создании карточки, пустые текстовые блоки над/под текстом удаляются (Task 127). Кнопки: текст/картинка/видео/файл/**таблица**/**Ж-жирный**/**цвет текста** (Task 136). Таблица: диалог выбора строк×колонок (NumberPicker 1..10, умолчание 2×2), блок JSON `"tbl"` (`r`,`c`,`cells` — HTML каждой ячейки), EditText в каждой ячейке с рамкой `bg_table_cell`, у таблицы кнопка удаления. Жирный (`ic_bold_t`) и цвет (`ic_text_color`, вертикальный ряд из 7 цветов) применяются к выделению, а без выделения — ко всему тексту последнего фокусного EditText (строки текста или ячейки таблицы), спаны `StyleSpan(BOLD)`/`ForegroundColorSpan` → `<b>`/`<font color>`; Task 139: форматирование (жирный/цвет) вынесено в хелпер `InfoTextFormat`, свёрнутое превью — в `InfoPreview`. Task 141: цвет/жирный в ячейках таблицы сохраняется (после смены спанов — явный `writeBack`/`writeCell`); пустой текстовый блок всегда вставляется ПЕРВЫМ элементом (`ensureTextLine` добавляет блок в позицию 0). Task 142: хелпер `listText(stored, comment)` — в списках показывается Info, а если оно пусто — Комментарий (MainActivity, HistoryActivity, HealthActivity, ProjectsActivity). Task 143: хелперы `fromHtmlTrimmed`/`toHtmlTrimmed` обрезают хвостовые `\n` при загрузке/записи блоков — лишние строки в EditText могут создавать только пользователь | Карточки редактирования |
| `MessageListItem` | `LinearLayout` | Универсальный элемент списка: иконка + 1..N строк текста + кнопки (Редактировать/Удалить, или Просмотр), разделитель `--5--` | Все списки (бывший TwoLineListItem, Task 125) |
| `FlyOutContainer` | `LinearLayout` | Выдвижной контейнер (fly-out) | Резерв |
| `StatusIconFactory` | (utility, final) | Иконки статусов записей по цветам состояний; статус рисуется полным словом (Draft/Work/Test/Ok/Hold/Cancel), шрифт автоуменьшается под ширину иконки (Task 132) | Списки |
| `HealthOperations` | (utility, final) | Построение Health-записи из livetypeRecord (запись здоровья заполняется полями шаблона LIVETYPE: Form, имя иконки, категория и т.п.); используется в `HealthActivity` (кнопка Add) и `MainQuickButtons` (Task 186) | Списки здоровья |
| `InfoBlocksAdapter` | `RecyclerView.Adapter` | Сетка вложений (1/4 ширины строки) и таблицы (viewType 4, `TableHolder`: сетка rows×cols EditText-ячеек), тап по вложению открывает стандартный просмотрщик; `focusedOrLastEditor()` — EditText где стоял курсор, `writeBack()` — явная запись HTML после смены спанов (Task 136) | `InfoFieldView` |

## 5.1. Векторные иконки (res/drawable)
| Группа иконок | Файлы | Что изменено | Где используется |
|---|---|---|---|
| Знаки Зодиака | `ic_ws_*.xml` (12 шт.) | Перерисованы под символы знаков (Овен, Телец, Близнецы, Рак, Лев, Дева, Весы, Скорпион, Стрелец, Козерог, Водолей, Рыбы); белые обводки, viewport 24×24, 32dp (Task 168) | `RussianCalendarView` |
| Китайские знаки | `ic_cn_*.xml` (12 шт.) | Перерисованы головы животных (особенно Собака, Лошадь, Обезьяна, Свинья, Крыса, Петух); тот же стиль (Task 168) | `RussianCalendarView` |
| Иконки типов записей | `ic_type_project.xml`, `ic_type_task.xml`, `ic_type_request.xml` | Единый вид «документ»; буква в левом верхнем углу: `P` (зелёная `#4CAF50`), `T` (красная `#F44336`), `R` (синяя `#0D47A1`); убрана `android:tint`, заданы явные цвета (Task 169) | `MainActivity.typeIconForForm`, `StatusIconFactory`, `MessageListItem` |
| Радость / шагомер | `ic_joy.xml`, `ic_pedometer.xml` | `ic_joy`: 2 бутылки (вино, коньяк) + рюмка коньяка; `ic_pedometer`: схематичный бегун с ветром (Task 170) | `HealthActivity.iconForForm`, `MainQuickButtons` |
| Схема здоровья | `ic_manschema.xml` | Векторная картинка тела (свинья): голова (`android:name="head"`), рыло, глаза/ноздри; 24×24 viewport, используется как полноэкранный фон на `HealthManDiagramActivity` и иконка кнопки `btnManGraph` на `HealthActivity` (Task 195) | `HealthActivity` (кнопка `btnManGraph`), `HealthManDiagramActivity` (полноэкранный ImageView) |

Удаление `ic_type_health_drink.xml`, `ic_type_health_eat.xml`, `ic_type_health_sport.xml` НЕ выполнено — все три ссылкуются в `MainActivity.typeIconForForm` (Case `HealthEat`/`HealthDrink`/`HealthSport`), поэтому они используются (Task 171).

Task 172 — иконка в списках активностей: в `MessageListItem` добавлен статический хелпер `resolveListIcon(Context, iconName, fallbackRes)` (аналог `MainQuickButtons.findIconDrawable` для кнопок): если у типа активности (поле `Icon` записи LIVETYPE) указано непустое имя существующего drawable — показывается этот ресурс, иначе иконка по типу (Form). Применено:
- `LivetypeActivity` (справочник «Типы жизнедеятельности») — `record.Icon` есть напрямую.
- `HealthActivity` (список «сама активность» за день) — иконка берется из поля `healthPlanRecord.Icon` (заполняется из шаблона `livetypeRecord` при создании записи, Task 173); если поле пусто — иконка жестко по `Form` (`iconForForm(Form)`). Промежуточная карта `Form → иконка` из LIVETYPE убрана (было 3 приоритета, стало 2: `record.Icon` → `iconForForm(Form)`).
`MainActivity` в основном списке явно скрывает формы здоровья (`shouldHideFromMainList`), поэтому переопределения иконки там не требуется.

## 6. Данные, передаваемые между экранами

- Карточка -> вызывающий экран: `Intent` result, extra `"calPlanRecord"` (Serializable) — сохраняет вызывающий экран.
- `ProjectsActivity`: extra `EXTRA_WORK_MODE` (boolean, режим «Рабочие»), `EXTRA_PRESELECT_FORM` (Form новой записи); Task 138 — extras `sourceForm`/`sourceUnid`/`sourceName` (режимы «Для проекта:/Для заявки:», фабрики `allIntent`/`projectIntent`/`requestIntent`/`linkedIntent`), результат карточек через `ActivityResultLauncher`.
- `SmsActivity`: extra `EXTRA_SMS_FOLDER` (FOLDER_ALL/FOLDER_INCOME/FOLDER_OUTCOME/FOLDER_TRASH); Корзина = записи без FromID и ToID.
- `SmsChatActivity`: extra `EXTRA_CONTACT_ID` (`"contactId"`); требует телефон 10 цифр у Ведущего или Контакта, иначе Toast и выход.
- `SmsViewActivity`: extra `EXTRA_SMS_RECORD` (`"smsRecord"`); тип записи — вычисляемое поле `smsRecord.DisplayType` (`effectiveType(vedushiiId)`): From и To разные и один из них Ведущий → по позиции Ведущего (от Ведущего — Outgoing, до Ведущего — Incoming), иначе сохранённый `Type` (Task 130).
- Кнопка «Переделать» (`btnRework`, иконка `ic_type_project`) на карточках Проекта/Задачи/Заявки (`BaseCalPlanEditActivity`): диалог выбора новой Form (Заявка: Проект/Задача; Проект: Задача/Заявка; Задача: Проект/Заявка) → `record.Form` меняется, запись переоткрывается в `InputCalPlanActivity`/`TaskActivity` (extra `calPlanRecord`, `activeDate`, `EXTRA_PROJECTS_FORM_MODE`) (Task 131).

## 7. Разрешения, влияющие на UI

- `INTERNET`, `ACCESS_NETWORK_STATE` — загрузка праздников (`RussianHolidaysFetcher`) и синхронизация с сервером (`SynchroCal`, Task 143; в манифесте `android:usesCleartextTraffic="true"` для http-адресов).
- `READ_PHONE_STATE` — телефон/IMEI устройства при старте (`MainActivity`).
- `ACTIVITY_RECOGNITION` — реальный шагомер Android 10+ (`Pedometer`).

## 8. Правила ведения файла (для ИИ)

1. После каждой выполненной задачи, затронувшей UI (новый/изменённый экран, контрол, меню, навигация, layout), ОБНОВИТЬ соответствующие разделы этого файла в том же сеансе работы.
2. Новые экраны добавлять в реестр раздела 2 (и иерархию раздела 3, если меняется наследование) с точными именами классов, layout-ов и таблиц backend.
3. Новые нестандартные контролы — в реестр раздела 5.
4. Новые пункты меню/переходы — в карту навигации раздела 4.
5. Не удалять реализованные пункты; нереализованное помечать «НЕ реализовано».
6. Формат: таблицы с точными именами (класс, файл, id) — это машиночитаемая часть для ИИ; текстовые пояснения — для архитектора.
7. Изменения backend-схемы (таблицы/менеджеры) фиксировать в `ArchitectureLocalBackEnd.md`, синхронизации — в `ArchitectureServerSynkhro.md`.

