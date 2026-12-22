# Chatone для Data Engineer

Исходная версия 1.5.0, [коммит f4d881e](https://github.com/Rudione/Chatone/tree/f4d881e7e7863fa63690b4a4054f15307fceaa7c). Ниже описана рабочая ветка с миграцией до версии 3 локальной БД. Для проверки нужны только вымышленные каналы и SQLite в памяти.

**Что хранит клиент.** Chatone объединяет Twitch и Kick. Каждый экземпляр приложения ведёт свою локальную базу. В ней есть кэш сообщений, настройки, учётные записи и дневные итоги просмотра. Число строк в `MessageEntity` показывает, сколько сообщений осталось у этого клиента. По нему нельзя восстановить весь эфир.

**С чего начать.** Проследи одно сообщение от [парсера Twitch][parser] до [SQL][msg], затем воспроизведи очистку двух каналов в разделе 4. Для этого хватит исходников и Python со стандартным модулем `sqlite3`. Сервер, токены и настоящая история чатов не нужны.

## 1. Где находится код

В [settings.gradle.kts](../settings.gradle.kts) подключено 11 модулей Gradle. Стрелка показывает зависимость от другого модуля. Пунктиром обозначен импорт Kotlin-фреймворка из Swift.

```mermaid
flowchart TD
    Android["androidApp · MainActivity"] --> TV["tv · TvAppScreens"]
    Android --> App["composeApp · общий клиент"]
    TV --> App
    IOS["iosApp · Swift / Xcode"] -.->|ComposeApp| App
    TV --> Icons["core/icons"]
    App --> Icons
    App --> Kick["platform/kick"]
    App --> Contracts["core/platform"]
    App --> Models["core/model"]
    App --> Network["core/network"]
    App --> Common["core/common"]
    App --> MVI["core/mvi"]
    App --> Security["core/security"]
    Kick --> Contracts
    Kick --> Network
    Kick --> Common
    Contracts --> Models
    Network --> Common
```

| Задача | Точка входа |
|---|---|
| Найти запуск клиента | [Desktop](../composeApp/src/desktopMain/kotlin/io/rudione/chatone/Main.kt#L84) запускается внутри `composeApp`. [Android](../androidApp/src/main/kotlin/io/rudione/chatone/MainActivity.kt#L81) выбирает обычные или телевизионные экраны. [iOS](../iosApp/iosApp/iOSApp.swift) использует [MainViewController](../composeApp/src/iosMain/kotlin/io/rudione/chatone/MainViewController.kt). |
| Понять общую модель | [ChatMessage][model] задаёт поля. [ChannelRef][ref] формирует ключ канала. [core/platform](../core/platform) задаёт контракты сессии, чата и авторизации. |
| Найти реализацию | Twitch живёт в [composeApp/data/remote][remote], Kick вынесен в [platform/kick][kick]. В [AppModule][di] видно, какие реализации Koin передаёт потребителям. |
| Проследить изменение экрана | В [presentation/chat][present] ищи `ChatViewModel` и `ChatScreen`. В [core/mvi](../core/mvi) — базовую ViewModel. В [domain][domain] — предметные правила. |
| Найти запись и чтение | [data/repository][repos] связывает модели с запросами. В [sqldelight][sql] лежат определения таблиц и именованные запросы. [data/local][local] открывает и дополняет базу. |
| Проверить окружение | [core/network](../core/network) отвечает за сеть, [core/common](../core/common) — за общие утилиты, [core/security](../core/security) — за работу с секретами. Версии зависимостей берутся из [каталога Gradle](../gradle/libs.versions.toml). |

## 2. Как сообщение доходит до диска

```mermaid
flowchart TD
    T["Twitch IRC · PRIVMSG"] --> C["ChatCore → ChannelLog"]
    C --> F["ChatFeedFollower"]
    F -->|onLive| L["ChatViewModel.deliverLive"]
    Gap["HistoryGapFiller → HistoryUnion"] -->|absorb| C
    F -->|история| H["mergeHistoryResult"]
    K["KickChatSession"] --> B["PlatformChatBridge"]
    B -->|Message| L
    B -->|History| H
    L -->|обновление состояния| UI["Лента на экране"]
    H --> UI
    L -->|если дошли до enqueue| Q["MessagePersistenceQueue"]
    Q -->|до 64 за транзакцию| R["ChatRepositoryImpl.saveMessages"]
    R --> DB[("MessageEntity")]
    DB -->|Twitch, пустая лента и свежие строки| UI
```

**Пример для отладки.** Пришло `m1`, связь оборвалась, за время разрыва отправлено `m2`. После восстановления пришло live-событие `m3`, затем история вернула `m2` и повтор `m3`. Если оба live-события прошли фильтры и записались, на экране будут `m1, m2, m3`, в таблице останутся `m1, m3`. В этом примере `m2` не поступало в очередь.

| Этап | Что проверить в коде |
|---|---|
| Twitch | [TwitchIrcClient][irc] передаёт `PRIVMSG` в `inbound.onMessage` и отдельно в поток `_messages`. [ChatCore][chatcore] пишет в журнал канала. [ChannelLog][log] отклоняет повтор непустого ID, пока тот в памяти. |
| Подписка | [ChatFeedFollower][follow] передаёт уже накопленную порцию через `onCatchUp`, даже если там есть события `Live`. Следующие `Live` идут в `onLive`. Пропуски заполняют [HistoryGapFiller][filler] и [HistoryUnion][union]. [Оба исторических пути][callbacks] обходят очередь записи. |
| Kick | [KickChatSession][session] отправляет историю и новые события раздельно. [PlatformChatBridge][bridge] передаёт историю на слияние, сообщения — в `platformMessages`. Активный канал обрабатывает `deliverLive`. |
| Решение о записи | [В deliverLive][live] уже показанное собственное сообщение может получить серверное подтверждение и выйти из метода до `enqueue`. Фильтр скрытых фраз тоже может остановить обработку. [Вызов enqueue][enqueue] идёт **до** проверки `if (!appended) return`. Добавление строки на экран и запись в БД не эквивалентны. |
| Другие каналы | [deliverBackground][background] обрабатывает модерацию и подсветку без вызова очереди истории. [Упоминания][mentionsVM] могут сохраниться отдельно. |
| Запись и чтение | [Очередь][queue] принимает до 32 768 сообщений на входе с общей оценкой до 24 МиБ. При длительной записи приложение переносит накопившиеся пакеты в локальный журнал. [Репозиторий][repo] пишет пакет в транзакции. При загрузке Twitch с `fetchRemote=true` и пустой лентой [чтение кэша][seed] требует известного `channelId` и отбирает строки за 24 часа из ограниченной выборки. Этот фильтр не удаляет записи. |

### Какие ключи и время брать

| Значение | Twitch | Kick |
|---|---|---|
| `channelName` | Ключ на основе логина, например `alice` | Ключ платформы, например `kick:alice` |
| `channelId` | `room-id` либо пустая строка | `kick:` и ID владельца |
| `userId` | `user-id` либо пустая строка | `kick:` и ID автора |
| `id` | ID из IRC. При отсутствии тега парсер генерирует локальный ID | ID сообщения без префикса платформы |
| `timestamp` | `tmi-sent-ts` либо текущее время клиента | Разобранный `createdAt` либо текущее время клиента |

Источники — [IrcMessageParser][parser], [KickMessageMapper][mapper] и [ChatMessage.platform][platformOf]. Время хранится в миллисекундах Unix. При отсутствии исходной метки клиент подставляет своё время. В строке нет признака этой подстановки. Непустой ID тоже не доказывает, что его выдал сервер.

`MessageEntity` хранит 18 полей. `badges`, `emotes`, `gifs` сериализуются в JSON. В модели есть `isFirstMessage`, `bits`, `sourceRoomId` и поля ответа, которых в таблице нет. Для метрик первого сообщения или общего чата нескольких каналов понадобятся дополнительные данные.

## 3. Схема локальной базы

**11 файлов .sq, 14 таблиц, 136 столбцов.** Теперь восемь явных индексов создаются в SQLDelight. В исходной версии семь объявлялись в схеме, ещё один добавлял [SchemaHealer][heal]. На диаграмме показан единственный внешний ключ v3 с `ON DELETE CASCADE`.

```mermaid
erDiagram
    ChannelFolderEntity ||--o{ ChannelFolderMapping : folderId
    ChannelFolderMapping {
        TEXT channelId PK "Ключ вкладки"
        TEXT folderId PK, FK
        INTEGER sortOrder
    }
    ChannelFolderEntity {
        TEXT id PK
        TEXT name
        INTEGER sortOrder
    }
```

**Остальные связи определяет код.** У `MessageEntity.channelId` нет внешнего ключа на `ChannelEntity`. Наличие канала в справочнике не гарантировано. При обогащении сначала замерь долю совпадений через `LEFT JOIN`. Упоминание получает ID сообщения, но может существовать отдельно. Аккаунты клиента не образуют справочник всех авторов чата.

| Таблица и определение | Первичный ключ | Что означает одна строка и где искать запись |
|---|---|---|
| [MessageEntity][msg] | `channelId, id` | Одно сохранённое сообщение. `INSERT OR REPLACE` заменяет совпадение внутри канала. В v1 одинаковые ID разных каналов конфликтовали. |
| [MentionEntity][mention] | `channelLogin, id` | Упоминание и его статус прочтения. Канал хранится как ключ вкладки, включая `kick:`. Одинаковые ID в разных каналах независимы. |
| [ModerationEventEntity][mod] | `id` | Одно действие над пользователем по схеме. Вызовов `insertEvent` в Kotlin не найдено. [История модерации][modRepo] загружается через Twitch GraphQL. |
| [AutomodRuleEntity][auto] | `id` | Правило `WORD` или `CHAT`, глобальное или для логина канала. `AutomodRepository` хранит настройки, количество срабатываний отсюда не получить. |
| [ChannelEntity][channel] | `id` | Снимок канала. `viewerCount` не даёт временной ряд. `saveChannel` реализован, прямых вызовов в Kotlin не найдено. |
| [ChannelFolderEntity][folders] | `id` | Папка и её состояние в интерфейсе. `ChannelFolderRepository` отвечает за обе таблицы папок. |
| [ChannelFolderMapping][folders] | `channelId, folderId` | Одна пара «канал и папка». Схема допускает несколько папок, интерфейс при переносе удаляет старую связь. Ключ вкладки разобран ниже. |
| [UserNicknameEntity][nick] | `twitchUserId` | Локальный псевдоним пользователя Twitch. `NicknameRepository`. |
| [UserNoteEntity][note] | `twitchUserId` | Личная заметка о пользователе Twitch. `UserNoteRepository`. |
| [TwitchAccountEntity][ta] | `userId` | Подключённая учётная запись Twitch. `AuthRepository`. Исключить из аналитических выгрузок. |
| [PlatformAccountEntity][pa] | `platform, userId` | Подключённая учётная запись платформы. `PlatformAccountRepository`. Исключить из выгрузок. |
| [WatchDayEntity][lab] | `date, channel` | Просмотр владельцем устройства за локальный день по логину. Длительность и сеансы. [WatchHistoryRepository][watch] применяет оба [лимита][limits], 365 дней и 12 000 строк. |
| [UploadHistoryEntity][lab] | `id` | Запись о загрузке файла. `UploadHistoryRepository` использует [окно 24 ч и лимит 100 записей][upload]. |
| [UploaderPresetEntity][lab] | `id` | Именованная конфигурация загрузчика. `UploaderPresetsRepository` ограничивает число пресетов восемью. |

На [Desktop][driver] SQLite открывает `.chatone/chatone.db` в домашнем каталоге. В Android и iOS используются платформенные драйверы. [DatabaseSchema][dbinit] перед миграцией со старой схемы дополняет недостающие поля. [Словарь данных и восстановление](database-audit.ru.md) описывают границы совместимости.

## 4. Как проверить изоляцию очистки

В `f4d881e` у [deleteOldMessages][delete] только подзапрос ограничен каналом. Прямой вызов мог удалить строки остальных каналов. Вызовов из основной логики на этом коммите не найдено. В рабочей ветке обе части используют `:channelId`, при равном времени приоритет определяет `id DESC`, отрицательный лимит отключает удаление.

**Опыт на 6 строках.** Для каждого случая в пустую БД добавлены `A1, A2, A3, B1, B2, B3`. Время растёт с номером. Оба варианта проверяются на SQLite в памяти.

| Запрос | Исходный SQL | Исправленный SQL |
|---|---|---|
| A, оставить 1 | A3 | A3, B1, B2, B3 |
| C отсутствует, оставить 1 | Пусто | Все 6 |
| A, оставить 10 | A1, A2, A3 | Все 6 |
| A, оставить 0 | Пусто | B1, B2, B3 |

<details>
<summary>Повторить опыт в Python из корня проекта без рабочей БД</summary>

Код читает текущий файл `Message.sq`. Запрос из `f4d881e` приведён для сравнения. Каждый сценарий начинает с новых данных.

```python
from pathlib import Path
import sqlite3

source = Path("composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/Message.sq").read_text(encoding="utf-8")
ddl = source.split("insertMessage:", 1)[0]
original = """DELETE FROM MessageEntity WHERE id NOT IN (
    SELECT id FROM MessageEntity WHERE channelId = ? ORDER BY timestamp DESC LIMIT ?)"""
candidate = source.split("deleteOldMessages:", 1)[1].split(";", 1)[0]
seed = """INSERT INTO MessageEntity
          (id,channelId,channelName,userId,username,displayName,message,timestamp)
          VALUES (?,?,?,'u1','u1','U1','demo',?)"""

def remaining(sql, params, tie=False):
    db = sqlite3.connect(":memory:")
    try:
        db.executescript(ddl)
        db.executemany(seed, [(c + str(i), c, c, 2 if tie and c == "A" and i == 3 else i)
                              for c in "AB" for i in range(1, 4)])
        def ids():
            return [r[0] for r in db.execute("SELECT id FROM MessageEntity ORDER BY id")]
        db.execute(sql, params)
        result = ids()
        db.execute(sql, params)
        assert ids() == result
        return result
    finally:
        db.close()

for channel, keep, tie in [("A",1,False), ("C",1,False), ("A",10,False),
                           ("A",0,False), ("A",1,True)]:
    before = remaining(original, (channel, keep), tie)
    after = remaining(candidate, {"channelId": channel, "keep": keep}, tie)
    wanted_a = ["A1","A2","A3"] if channel == "C" or keep >= 3 else (["A3"] if keep else [])
    assert after == wanted_a + ["B1","B2","B3"]
    print(channel, keep, tie, before, "->", after)
```

</details>

Драйвер и привязка параметров отдельно проверяются в [MessageStorageTest](../composeApp/src/desktopTest/kotlin/io/rudione/chatone/data/local/MessageStorageTest.kt).

## 5. Как устроены папки

[MainViewModel][move] передаёт в [репозиторий][folderRepo] ключ вкладки. Для канала `id='42'`, `login='alice'` это `alice`, для Kick — `kick:alice`. Поле `ChannelFolderMapping.channelId` сохраняет старое имя. Сравнивать его с `MessageEntity.channelId` нельзя.

В v1 внешний ключ на `ChannelEntity.id` мог отвергнуть корректную вкладку, а соединение по ID давало пустой результат. В v2 папка обязательна, строка справочника для вкладки не требуется. Для восстановления вкладок читай сами ключи. Выборка метаданных использует `ChannelEntity.login` и может быть неполной. При повторном сохранении существующей папки репозиторий делает `UPDATE`, перенос убирает все прошлые привязки ключа в транзакции. При миграции действующая связь приоритетнее устаревшего дубля. Вкладки без единой сохранившейся папки восстанавливаются в свёрнутых папках `Recovered`.

[Миграция](../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/1.sqm) также согласует значение по умолчанию `consecutiveNumbersThreshold` с `AutomodRule.sq`. Явно сохранённые значения остаются прежними.

## 6. Что считать в первой версии отчёта

Начни с вопроса «На какую минуту по метке события приходится больше всего сохранённых сообщений канала?» `timestamp` может содержать клиентскую подстановку. По нему нельзя определить минуту записи в БД. Запрос считает строки с непустым ID. Сообщение с неизвестным автором входит в объём, но не увеличивает число известных авторов.

```sql
SELECT (timestamp / 60000) * 60000 AS minute_utc_ms,
       COUNT(*) AS stored_messages,
       COUNT(DISTINCT NULLIF(TRIM(userId), '')) AS known_authors
FROM MessageEntity
WHERE channelId = :channel
  AND timestamp >= :start_ms AND timestamp < :end_ms
  AND TRIM(id) <> ''
GROUP BY minute_utc_ms
ORDER BY minute_utc_ms;
```

Передавай непустой `channelId` и время Unix в миллисекундах. Событие ровно в 12:01:00 относится к новой минуте. Отсутствующая строка результата означает, что нет подходящих сохранённых сообщений. Без наблюдения за соединением отличить тишину от пропуска нельзя.

**Контроль из плана.** В одном канале приходят `m1/u1` в 12:00:05, `m2/u1` в 12:00:25 и `m3/u2` в 12:01:00. Потом из истории возвращаются повтор `m2` и пропущенное `m4/u2` с отметкой 12:00:50. Время указано в UTC.

| Что попало в БД | 12:00, сообщений / авторов | 12:01, сообщений / авторов | Весь интервал, сообщений / авторов |
|---|---|---|---|
| Записаны только первые три | 2 / 1 | 1 / 1 | 3 / 2 |
| Все пять доставок явно загружены в тесте | 3 / 2 | 1 / 1 | 4 / 2 |

Повторная загрузка тех же пяти записей сохранила результат. Для числа авторов за период повтори `COUNT(DISTINCT …)` за весь интервал без группировки. Сумма 2 + 1 дважды учтёт `u2`. Если к первой минуте добавить строку с пустым `userId`, в полном тестовом наборе получится 4 сообщения и 2 известных автора за эту минуту.

### Как интерпретировать пропуски

**Очередь и пропуски.** При исчерпании одного из двух лимитов `enqueue` отклоняет новую запись в кэш. Чтение чата продолжается. Дальше могут находиться до восьми пакетов по 64 сообщения в памяти и до 128 МиБ отложенных пакетов на диске. Отклонения, пропуски без ключа и окончательные ошибки транзакции считаются отдельно. После сбоя предусмотрено до двух повторов пакетной записи, затем отдельные транзакции и восстановление из локального журнала. При `IllegalArgumentException` писатель делит пакет пополам до выделения ошибочной строки. У Kick [отдельный буфер подписки](../platform/kick/src/commonMain/kotlin/io/rudione/chatone/platform/kick/realtime/KickPublicationSubscription.kt) имеет собственную границу в 16 384 публикации и 24 МиБ по расчётной стоимости. Переполнение затрагивает только соответствующего потребителя. Буфер вывода сессии на 2 048 событий и [platformMessages][flow] на 1 024 ожидают потребителя. Подробнее в [разборе потоков](data-flow.ru.md).

**Индексы.** Сравни [замеры](performance-report.ru.md) и план выполнения перед добавлением полей в индекс. Размер файла и стоимость записи важны для локального клиента.

**Дедупликация.** Когда известен только логин, запись получает резервный ключ `tab:alice` или `tab:kick:alice`. Миграция v1 → v2 формирует такой же ключ для старых сообщений с известным именем. Очередь пропускает новые сообщения без ID или без обоих идентификаторов канала и увеличивает счётчик. Если у двух доставок совпадают ID и ключ вкладки с учётом платформы и регистра ASCII, запись с номером комнаты вытесняет временную в одной транзакции. Порядок прихода не важен. Разные номера комнат сохраняются раздельно. Старые дубли без повторной доставки и смену логина проверяй отдельно. Повтор упоминания в том же канале сохраняет статус прочтения.

### Что проверить при ревью записи

- Значения передавай параметрами SQLDelight. Имена таблиц и варианты сортировки выбирай из фиксированного списка в коде. [Рекомендации OWASP по параметрам SQL](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html).
- Для экспорта используй файловый API и заранее заданные поля. Не превращай текст чата, имена каналов и значения из БД в команды оболочки. [Рекомендации OWASP по системным командам](https://cheatsheetseries.owasp.org/cheatsheets/OS_Command_Injection_Defense_Cheat_Sheet.html).
- Для демонстрации хватит минутных агрегатов и признака покрытия. Исключи сообщения, логины, личные заметки, параметры загрузчиков, токены и файл рабочей БД. Добавь тест сохранения и чтения обычного текста с кавычками, переносами строк и Unicode.

Проверка охватывает исходники и синтетические SQL-сценарии. Она не устанавливает объём потерь у пользователей, конфигурацию каждой установленной БД или отсутствие уязвимостей.

[parser]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/util/chat/IrcMessageParser.kt#L129
[model]: ../core/model/src/commonMain/kotlin/io/rudione/chatone/domain/model/ChatMessage.kt
[ref]: ../core/model/src/commonMain/kotlin/io/rudione/chatone/domain/model/ChannelRef.kt
[remote]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/remote
[kick]: ../platform/kick
[di]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/di/AppModule.kt#L307
[present]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat
[domain]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/domain
[repos]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/repository
[sql]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local
[local]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/local
[irc]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/remote/TwitchIrcClient.kt#L270
[chatcore]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/chat/core/ChatCore.kt#L47
[log]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/chat/core/ChannelLog.kt#L25
[follow]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat/feed/ChatFeedFollower.kt#L18
[filler]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/chat/core/HistoryGapFiller.kt
[union]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/chat/core/HistoryUnion.kt
[callbacks]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat/ChatViewModel.kt#L378
[session]: ../platform/kick/src/commonMain/kotlin/io/rudione/chatone/platform/kick/chat/KickChatSession.kt#L54
[bridge]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat/ChatViewModel.kt#L2038
[live]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat/ChatViewModel.kt#L2793
[enqueue]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat/ChatViewModel.kt#L2944
[background]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat/ChatViewModel.kt#L2977
[mentionsVM]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/main/MainViewModel.kt#L1634
[queue]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/repository/MessagePersistenceQueue.kt#L25
[repo]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/repository/ChatRepository.kt#L22
[seed]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat/ChatViewModel.kt#L2596
[mapper]: ../platform/kick/src/commonMain/kotlin/io/rudione/chatone/platform/kick/chat/KickMessageMapper.kt#L15
[platformOf]: ../core/model/src/commonMain/kotlin/io/rudione/chatone/domain/model/ChatMessagePlatform.kt
[heal]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/local/SchemaHealer.kt
[msg]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/Message.sq
[mention]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/Mention.sq
[mod]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/ModerationEvent.sq
[auto]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/AutomodRule.sq
[modRepo]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/repository/ModerationHistoryRepository.kt#L43
[channel]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/Channel.sq
[folders]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/ChannelFolder.sq#L10
[nick]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/UserNickname.sq
[note]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/UserNote.sq
[ta]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/TwitchAccount.sq
[pa]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/PlatformAccount.sq
[lab]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/Laboratory.sq
[watch]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/repository/WatchHistoryRepository.kt#L109
[limits]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/domain/laboratory/WatchHistory.kt#L54
[upload]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/domain/model/UploadHistory.kt#L19
[driver]: ../composeApp/src/desktopMain/kotlin/io/rudione/chatone/data/local/DatabaseDriverFactory.jvm.kt#L10
[dbinit]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/local/DatabaseDriverFactory.kt#L14
[delete]: ../composeApp/src/commonMain/sqldelight/io/rudione/chatone/data/local/Message.sq#L62
[move]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/main/MainViewModel.kt#L1226
[folderRepo]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/data/repository/ChannelFolderRepository.kt#L52
[flow]: ../composeApp/src/commonMain/kotlin/io/rudione/chatone/presentation/chat/ChatViewModel.kt#L366
