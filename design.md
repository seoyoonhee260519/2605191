# YouTube Random Player - 설계서

> 좋아하는 유튜브 채널 중 하나를 선택하면, 해당 채널의 영상을 무작위로 재생하는 안드로이드 앱

---

## 1. 프로젝트 개요

### 1.1 컨셉
- 사용자가 등록한 유튜브 채널 목록에서 채널 하나를 탭하면, 그 채널의 영상 중 하나를 무작위로 선택해 외부 앱(Brave, NewPipe, YouTube 등)으로 재생
- **재생 범위**:
  - **단일 채널 모드**: 특정 채널 안에서만 영상 선택
  - **전체 채널 모드**: 등록된 모든 채널을 통합한 풀(pool)에서 영상 선택 (운에 더 맡기기)
- **재생 모드**:
  - **랜덤(Shuffle)**: 무작위 1개 선택
  - **최신순(Newest first)**: 업로드 날짜 내림차순으로 순차 재생
  - **오래된 순(Oldest first)**: 업로드 날짜 오름차순으로 순차 재생
- **기간 필터**: 채널 전체 영상 또는 특정 기간 범위 내 영상에서 선택 (예: "최근 1년", "2020-2022", "2023년 이후")
- 추천 알고리즘 배제, "내가 좋아하는 채널만 운에 맡기고 보기"가 핵심 가치

### 1.2 사용 환경
- **사용자**: 개발자 본인 1인 (개인용)
- **채널 관리**: PC에서 Google Sheets로 관리 (모바일에서 URL 입력 불편 해소)
- **재생**: 외부 앱 인텐트로 위임 (광고 차단은 Brave/NewPipe에서 처리)

### 1.3 핵심 가치
- 모바일 앱은 **재생에만 집중**, 채널 관리는 PC에서
- 광고 차단은 외부 앱에 위임 (앱 내 플레이어 미사용)
- YouTube API 할당량 보호를 위한 로컬 캐싱

---

## 2. 기술 스택

| 영역 | 기술 |
|------|------|
| 언어 | Kotlin |
| 최소 SDK | API 26 (Android 8.0) |
| 타겟 SDK | 최신 (API 34+) |
| UI | Jetpack Compose + Material 3 |
| 아키텍처 | MVVM + Repository |
| 비동기 | Kotlin Coroutines + Flow |
| 로컬 DB | Room |
| 네트워크 | Retrofit2 + OkHttp + Gson |
| 이미지 로딩 | Coil |
| DI | (선택) Hilt — 안 써도 무방 |

### 2.1 Gradle 의존성

```kotlin
dependencies {
    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.8.2")

    // Lifecycle / ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Retrofit + OkHttp
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Coil (이미지)
    implementation("io.coil-kt:coil-compose:2.5.0")

    // DataStore (설정 저장)
    implementation("androidx.datastore:datastore-preferences:1.0.0")
}
```

---

## 3. 아키텍처

### 3.1 전체 흐름도

```
┌─────────────────────┐
│   PC 브라우저       │
│   Google Sheets     │  ← 사용자가 채널 URL 추가/삭제
└──────────┬──────────┘
           │ (CSV export)
           ▼
┌─────────────────────────────────────────────┐
│            Android App                       │
│                                              │
│  ┌────────────────────────────────────┐    │
│  │  UI Layer (Compose)                │    │
│  │  - ChannelListScreen               │    │
│  │  - SettingsScreen                  │    │
│  └──────────────┬─────────────────────┘    │
│                 │                           │
│  ┌──────────────▼─────────────────────┐    │
│  │  ViewModel Layer                   │    │
│  │  - ChannelListViewModel            │    │
│  │  - SettingsViewModel               │    │
│  └──────────────┬─────────────────────┘    │
│                 │                           │
│  ┌──────────────▼─────────────────────┐    │
│  │  Repository Layer                  │    │
│  │  - ChannelRepository               │    │
│  │  - SettingsRepository              │    │
│  └─────┬──────────────────────┬───────┘    │
│        │                      │             │
│  ┌─────▼──────┐         ┌─────▼─────┐      │
│  │ Local      │         │ Remote    │      │
│  │ (Room)     │         │ (Retrofit)│      │
│  │ - Channels │         │ - YouTube │      │
│  │ - Videos   │         │ - Sheets  │      │
│  └────────────┘         └─────┬─────┘      │
│                               │             │
│  ┌────────────────────────────▼──────┐     │
│  │  VideoPlayer (Intent 전달)        │     │
│  └────────────────┬──────────────────┘     │
└───────────────────┼─────────────────────────┘
                    │
                    ▼
        ┌──────────────────────┐
        │ 외부 앱 (Brave 등)   │ ← 광고 차단된 재생
        └──────────────────────┘
```

### 3.2 패키지 구조

```
com.example.randomtuber/
├── MainActivity.kt
├── RandomTuberApp.kt                  # Application 클래스
│
├── data/
│   ├── local/
│   │   ├── AppDatabase.kt
│   │   ├── dao/
│   │   │   ├── ChannelDao.kt
│   │   │   ├── VideoDao.kt
│   │   │   └── PlaybackSessionDao.kt
│   │   └── entity/
│   │       ├── ChannelEntity.kt
│   │       ├── VideoEntity.kt
│   │       └── PlaybackSessionEntity.kt
│   │
│   ├── remote/
│   │   ├── youtube/
│   │   │   ├── YouTubeApi.kt
│   │   │   ├── YouTubeApiClient.kt
│   │   │   └── dto/
│   │   │       ├── ChannelResponse.kt
│   │   │       └── PlaylistItemsResponse.kt
│   │   └── sheets/
│   │       └── GoogleSheetsClient.kt
│   │
│   ├── repository/
│   │   ├── ChannelRepository.kt
│   │   └── SettingsRepository.kt
│   │
│   └── preferences/
│       └── AppPreferences.kt          # DataStore
│
├── domain/
│   └── model/
│       ├── Channel.kt
│       ├── Video.kt
│       ├── DateFilter.kt              # 기간 필터 sealed class
│       ├── PlayScope.kt               # 단일/전체 채널 sealed class
│       ├── PlayMode.kt                # 랜덤/최신/오래된 enum
│       └── PickResult.kt              # 재생 결과 sealed class
│
├── ui/
│   ├── theme/
│   │   ├── Color.kt
│   │   ├── Theme.kt
│   │   └── Type.kt
│   │
│   ├── navigation/
│   │   └── NavGraph.kt
│   │
│   ├── channels/
│   │   ├── ChannelListScreen.kt
│   │   ├── ChannelListViewModel.kt
│   │   └── components/
│   │       ├── ChannelCard.kt
│   │       ├── PlayModeSelector.kt    # 랜덤/최신/오래된 SegmentedButton
│   │       ├── DateFilterChips.kt     # 메인 화면 상단 칩
│   │       ├── DateFilterDialog.kt    # 사용자 지정 다이얼로그
│   │       └── PlayAllFab.kt          # 전체 채널 재생 FAB
│   │
│   └── settings/
│       ├── SettingsScreen.kt
│       └── SettingsViewModel.kt
│
└── util/
    ├── VideoPlayer.kt                 # 외부 앱 인텐트
    ├── ChannelUrlParser.kt            # URL → channelId
    └── CsvParser.kt                   # 시트 CSV 파싱
```

---

## 4. 데이터 모델

### 4.1 Room 엔티티

**ChannelEntity**
```kotlin
@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey val channelId: String,        // UCxxxxxxxxxx
    val channelName: String,
    val handle: String?,                       // @handle (있을 때만)
    val thumbnailUrl: String,
    val uploadsPlaylistId: String,             // UUxxxxxxxxxx
    val videoCount: Int,
    val lastSyncedAt: Long,                    // 마지막 영상 목록 동기화
    val isEnabled: Boolean = true              // 비활성화 시 목록에 안 보임
)
```

**VideoEntity**
```kotlin
@Entity(
    tableName = "videos",
    foreignKeys = [ForeignKey(
        entity = ChannelEntity::class,
        parentColumns = ["channelId"],
        childColumns = ["channelId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [
        Index("channelId"),
        Index("publishedAtMillis")              // 기간 필터 쿼리 최적화
    ]
)
data class VideoEntity(
    @PrimaryKey val videoId: String,
    val channelId: String,
    val title: String,
    val thumbnailUrl: String,
    val publishedAt: String,                   // ISO 8601 (원본 보존, 표시용)
    val publishedAtMillis: Long,               // epoch millis (필터/정렬용)
    val isExcluded: Boolean = false            // 사용자가 제외한 영상
)
```

### 4.2 DataStore (설정)

```kotlin
object PreferenceKeys {
    val SHEET_ID = stringPreferencesKey("sheet_id")
    val PLAYER_PACKAGE = stringPreferencesKey("player_package")  // "com.brave.browser" 등
    val SYNC_INTERVAL_HOURS = intPreferencesKey("sync_interval_hours")  // 기본 24
    val EXCLUDE_RECENT_COUNT = intPreferencesKey("exclude_recent_count")  // 최근 N개 제외

    // 기간 필터 기본 프리셋 (앱 전역 기본값, 채널별로 오버라이드 가능)
    val DEFAULT_DATE_FILTER_TYPE = stringPreferencesKey("default_date_filter_type")  // "ALL", "LAST_N_DAYS", "YEAR_RANGE", "CUSTOM"
    val DEFAULT_DATE_FILTER_DAYS = intPreferencesKey("default_date_filter_days")     // LAST_N_DAYS용
    val DEFAULT_DATE_FILTER_START = longPreferencesKey("default_date_filter_start")  // epoch millis
    val DEFAULT_DATE_FILTER_END = longPreferencesKey("default_date_filter_end")      // epoch millis

    // 재생 모드 기본값
    val DEFAULT_PLAY_MODE = stringPreferencesKey("default_play_mode")    // "SHUFFLE" | "NEWEST_FIRST" | "OLDEST_FIRST"
}
```

### 4.3 기간 필터 모델 (도메인)

```kotlin
sealed class DateFilter {
    /** 전체 영상 */
    object All : DateFilter()

    /** 최근 N일 (예: 365일 = 최근 1년) */
    data class LastNDays(val days: Int) : DateFilter()

    /** 연도 범위 (예: 2020~2022) — 양 끝 포함 */
    data class YearRange(val startYear: Int, val endYear: Int) : DateFilter()

    /** 임의 날짜 범위 (epoch millis, 양 끝 포함) */
    data class Custom(val startMillis: Long, val endMillis: Long) : DateFilter()

    /** Room 쿼리용 millis 범위로 변환. All이면 null 반환 */
    fun toMillisRange(now: Long = System.currentTimeMillis()): LongRange? = when (this) {
        is All -> null
        is LastNDays -> (now - days * 24L * 60 * 60 * 1000)..now
        is YearRange -> {
            val zone = java.time.ZoneId.systemDefault()
            val start = java.time.LocalDate.of(startYear, 1, 1)
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val end = java.time.LocalDate.of(endYear, 12, 31)
                .atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
            start..end
        }
        is Custom -> startMillis..endMillis
    }
}
```

### 4.4 재생 범위 & 재생 모드 (도메인)

```kotlin
/** 어떤 채널 풀(pool)에서 영상을 뽑을지 */
sealed class PlayScope {
    /** 특정 채널 1개 */
    data class SingleChannel(val channelId: String) : PlayScope()

    /** 등록된 모든 활성 채널 통합 */
    object AllChannels : PlayScope()
}

/** 어떤 순서로 재생할지 */
enum class PlayMode {
    /** 무작위 */
    SHUFFLE,
    /** 최신순 (publishedAt DESC) */
    NEWEST_FIRST,
    /** 오래된 순 (publishedAt ASC) */
    OLDEST_FIRST
}
```

### 4.5 재생 세션 (Playback Session)

순차 재생(`NEWEST_FIRST` / `OLDEST_FIRST`) 시 "다음 영상"이 무엇인지 추적하기 위한 진행 상태.
SHUFFLE 모드는 세션 불필요 (매번 새로 뽑음).

```kotlin
@Entity(tableName = "playback_sessions")
data class PlaybackSessionEntity(
    @PrimaryKey val sessionKey: String,   // PlayScope + PlayMode + DateFilter 조합의 해시
    val scopeType: String,                 // "SINGLE" | "ALL"
    val channelId: String?,                // SingleChannel일 때만
    val playMode: String,                  // "NEWEST_FIRST" | "OLDEST_FIRST"
    val filterSignature: String,           // DateFilter 직렬화 (변경 시 세션 리셋 판단)
    val lastPlayedVideoId: String?,        // 마지막으로 재생한 영상
    val lastPlayedPublishedAtMillis: Long?,// 다음 영상 결정용 커서
    val updatedAt: Long
)
```

**세션 키 생성 규칙**:
- `SingleChannel(UC123) + NEWEST_FIRST + LastNDays(365)` → `"single:UC123:NEWEST:filter_hash"`
- `AllChannels + OLDEST_FIRST + All` → `"all:OLDEST:filter_hash"`
- 필터가 바뀌면 키가 달라지므로 자연스럽게 새 세션 시작

### 4.6 Google Sheets 구조

사용자가 PC에서 관리할 스프레드시트:

| A: 채널 URL | B: 메모 | C: 활성화 |
|-------------|---------|-----------|
| https://www.youtube.com/@channel1 | 코딩 채널 | TRUE |
| https://www.youtube.com/@channel2 | 요리 채널 | TRUE |
| https://www.youtube.com/channel/UCxxxxx | 음악 | FALSE |

**중요 설정**:
- 파일 → 공유 → "링크가 있는 모든 사용자" → **뷰어 권한**
- 첫 행은 헤더 (코드에서 1행 skip)
- API 키 없이 CSV로 읽기 가능:
  ```
  https://docs.google.com/spreadsheets/d/{SHEET_ID}/export?format=csv
  ```

---

## 5. 핵심 기능 명세

### 5.1 채널 동기화 (Sheets → 앱)

**트리거**: 앱 실행 시, 또는 메인 화면 Pull-to-refresh

**플로우**:
1. DataStore에서 `SHEET_ID` 읽기
2. `https://docs.google.com/spreadsheets/d/{ID}/export?format=csv` 호출
3. CSV 파싱 → 채널 URL 목록
4. 각 URL에서 channelId 또는 handle 추출 (`ChannelUrlParser`)
5. YouTube API `channels.list` 호출로 각 채널의 메타데이터 + uploadsPlaylistId 획득
6. Room DB의 `channels` 테이블에 upsert
7. 시트에 없는 채널은 DB에서 삭제 (cascade로 videos도 함께)

**채널 URL 형식 처리**:
| 형식 | 처리 방법 |
|------|-----------|
| `youtube.com/channel/UCxxx` | UCxxx 직접 사용 |
| `youtube.com/@handle` | `forHandle` 파라미터로 조회 |
| `youtube.com/c/customName` | `search.list`로 검색 (할당량 비쌈) |
| `youtube.com/user/legacyName` | `forUsername` 파라미터로 조회 |

### 5.2 영상 목록 동기화 (채널 → 영상 캐시)

**트리거**: 채널 카드 길게 누르기 → "새로고침", 또는 `lastSyncedAt + syncInterval` 경과 시

**플로우**:
1. 채널의 `uploadsPlaylistId` 사용
2. `playlistItems.list` 페이지네이션 호출 (`pageToken` 반복)
3. 전체 영상 정보 수집 → Room의 `videos` 테이블 upsert
4. `channels.lastSyncedAt` 갱신

**API 비용**:
- `channels.list`: 1 unit/호출
- `playlistItems.list`: 1 unit/호출 (50개씩)
- 예: 영상 1,000개 채널 = 1 + 20 = 21 units
- 일일 무료 한도 10,000 units → 캐싱 필수

### 5.3 영상 선택 및 재생

**입력 3축**:
1. `PlayScope`: 어디서 뽑을지 (단일 채널 / 전체 채널)
2. `PlayMode`: 어떻게 뽑을지 (랜덤 / 최신순 / 오래된 순)
3. `DateFilter`: 어느 기간에서 뽑을지

**VideoDao 쿼리 예시**:
```kotlin
@Dao
interface VideoDao {
    // ===== 단일 채널 =====

    @Query("""
        SELECT * FROM videos
        WHERE channelId = :channelId AND isExcluded = 0
          AND (:startMillis IS NULL OR publishedAtMillis >= :startMillis)
          AND (:endMillis IS NULL OR publishedAtMillis <= :endMillis)
    """)
    suspend fun getChannelVideos(
        channelId: String,
        startMillis: Long?,
        endMillis: Long?
    ): List<VideoEntity>

    /** 단일 채널, 커서보다 오래된 영상 중 가장 최신 (NEWEST_FIRST 다음 영상) */
    @Query("""
        SELECT * FROM videos
        WHERE channelId = :channelId AND isExcluded = 0
          AND (:startMillis IS NULL OR publishedAtMillis >= :startMillis)
          AND (:endMillis IS NULL OR publishedAtMillis <= :endMillis)
          AND (:cursorMillis IS NULL OR publishedAtMillis < :cursorMillis)
        ORDER BY publishedAtMillis DESC
        LIMIT 1
    """)
    suspend fun nextNewerFirst(
        channelId: String,
        startMillis: Long?,
        endMillis: Long?,
        cursorMillis: Long?
    ): VideoEntity?

    /** 단일 채널, 커서보다 새 영상 중 가장 오래된 것 (OLDEST_FIRST 다음 영상) */
    @Query("""
        SELECT * FROM videos
        WHERE channelId = :channelId AND isExcluded = 0
          AND (:startMillis IS NULL OR publishedAtMillis >= :startMillis)
          AND (:endMillis IS NULL OR publishedAtMillis <= :endMillis)
          AND (:cursorMillis IS NULL OR publishedAtMillis > :cursorMillis)
        ORDER BY publishedAtMillis ASC
        LIMIT 1
    """)
    suspend fun nextOlderFirst(
        channelId: String,
        startMillis: Long?,
        endMillis: Long?,
        cursorMillis: Long?
    ): VideoEntity?

    // ===== 전체 채널 (활성 채널만) =====

    @Query("""
        SELECT v.* FROM videos v
        INNER JOIN channels c ON v.channelId = c.channelId
        WHERE c.isEnabled = 1 AND v.isExcluded = 0
          AND (:startMillis IS NULL OR v.publishedAtMillis >= :startMillis)
          AND (:endMillis IS NULL OR v.publishedAtMillis <= :endMillis)
    """)
    suspend fun getAllChannelVideos(
        startMillis: Long?,
        endMillis: Long?
    ): List<VideoEntity>

    @Query("""
        SELECT v.* FROM videos v
        INNER JOIN channels c ON v.channelId = c.channelId
        WHERE c.isEnabled = 1 AND v.isExcluded = 0
          AND (:startMillis IS NULL OR v.publishedAtMillis >= :startMillis)
          AND (:endMillis IS NULL OR v.publishedAtMillis <= :endMillis)
          AND (:cursorMillis IS NULL OR v.publishedAtMillis < :cursorMillis)
        ORDER BY v.publishedAtMillis DESC
        LIMIT 1
    """)
    suspend fun nextNewerFirstAll(
        startMillis: Long?,
        endMillis: Long?,
        cursorMillis: Long?
    ): VideoEntity?

    @Query("""
        SELECT v.* FROM videos v
        INNER JOIN channels c ON v.channelId = c.channelId
        WHERE c.isEnabled = 1 AND v.isExcluded = 0
          AND (:startMillis IS NULL OR v.publishedAtMillis >= :startMillis)
          AND (:endMillis IS NULL OR v.publishedAtMillis <= :endMillis)
          AND (:cursorMillis IS NULL OR v.publishedAtMillis > :cursorMillis)
        ORDER BY v.publishedAtMillis ASC
        LIMIT 1
    """)
    suspend fun nextOlderFirstAll(
        startMillis: Long?,
        endMillis: Long?,
        cursorMillis: Long?
    ): VideoEntity?

    /** 현재 필터 + 범위에서 영상 개수 (UI 표시용) */
    @Query("""
        SELECT COUNT(*) FROM videos v
        INNER JOIN channels c ON v.channelId = c.channelId
        WHERE (:channelId IS NULL OR v.channelId = :channelId)
          AND c.isEnabled = 1 AND v.isExcluded = 0
          AND (:startMillis IS NULL OR v.publishedAtMillis >= :startMillis)
          AND (:endMillis IS NULL OR v.publishedAtMillis <= :endMillis)
    """)
    suspend fun countVideos(
        channelId: String?,
        startMillis: Long?,
        endMillis: Long?
    ): Int
}
```

**Repository 핵심 메서드**:
```kotlin
class ChannelRepository(
    private val videoDao: VideoDao,
    private val sessionDao: PlaybackSessionDao
) {
    suspend fun pickNextVideo(
        scope: PlayScope,
        mode: PlayMode,
        filter: DateFilter
    ): PickResult {
        val range = filter.toMillisRange()
        val start = range?.first
        val end = range?.last

        return when (mode) {
            PlayMode.SHUFFLE -> pickShuffle(scope, start, end)
            PlayMode.NEWEST_FIRST -> pickSequential(scope, mode, filter, start, end)
            PlayMode.OLDEST_FIRST -> pickSequential(scope, mode, filter, start, end)
        }
    }

    private suspend fun pickShuffle(
        scope: PlayScope,
        start: Long?,
        end: Long?
    ): PickResult {
        val videos = when (scope) {
            is PlayScope.SingleChannel -> videoDao.getChannelVideos(scope.channelId, start, end)
            PlayScope.AllChannels -> videoDao.getAllChannelVideos(start, end)
        }
        val picked = videos.randomOrNull() ?: return PickResult.Empty
        return PickResult.Success(picked)
    }

    private suspend fun pickSequential(
        scope: PlayScope,
        mode: PlayMode,
        filter: DateFilter,
        start: Long?,
        end: Long?
    ): PickResult {
        val sessionKey = buildSessionKey(scope, mode, filter)
        val session = sessionDao.get(sessionKey)
        val cursor = session?.lastPlayedPublishedAtMillis

        val next: VideoEntity? = when (mode) {
            PlayMode.NEWEST_FIRST -> when (scope) {
                is PlayScope.SingleChannel ->
                    videoDao.nextNewerFirst(scope.channelId, start, end, cursor)
                PlayScope.AllChannels ->
                    videoDao.nextNewerFirstAll(start, end, cursor)
            }
            PlayMode.OLDEST_FIRST -> when (scope) {
                is PlayScope.SingleChannel ->
                    videoDao.nextOlderFirst(scope.channelId, start, end, cursor)
                PlayScope.AllChannels ->
                    videoDao.nextOlderFirstAll(start, end, cursor)
            }
            else -> null
        }

        return if (next == null) {
            PickResult.EndOfSequence  // 다 봤음. 사용자에게 안내
        } else {
            // 세션 업데이트 (커서 전진)
            sessionDao.upsert(
                PlaybackSessionEntity(
                    sessionKey = sessionKey,
                    scopeType = if (scope is PlayScope.SingleChannel) "SINGLE" else "ALL",
                    channelId = (scope as? PlayScope.SingleChannel)?.channelId,
                    playMode = mode.name,
                    filterSignature = filter.toString(),
                    lastPlayedVideoId = next.videoId,
                    lastPlayedPublishedAtMillis = next.publishedAtMillis,
                    updatedAt = System.currentTimeMillis()
                )
            )
            PickResult.Success(next)
        }
    }

    suspend fun resetSession(scope: PlayScope, mode: PlayMode, filter: DateFilter) {
        sessionDao.delete(buildSessionKey(scope, mode, filter))
    }
}

sealed class PickResult {
    data class Success(val video: VideoEntity) : PickResult()
    object Empty : PickResult()              // 필터 결과 0개
    object EndOfSequence : PickResult()      // 순차 재생 끝까지 봄
}
```

**전체 플로우**:
1. 현재 ViewModel state에서 `PlayScope`, `PlayMode`, `DateFilter` 읽기
2. `repository.pickNextVideo(scope, mode, filter)` 호출
3. 결과에 따라:
   - `Success` → `VideoPlayer.play()` → 외부 앱으로 인텐트
   - `Empty` → SnackBar "이 조건에 영상이 없습니다" + 필터 해제 액션
   - `EndOfSequence` → SnackBar "끝까지 다 봤습니다" + "처음부터 다시" 버튼 → `resetSession()` 호출 후 재시도

**세션 자동 리셋 정책**:
- 사용자가 모드/범위/필터를 변경하면 `sessionKey`가 자동으로 바뀌므로 별도 리셋 불필요
- 동일 조건으로 다시 들어오면 이전에 마지막으로 본 영상의 다음부터 재생됨 (정주행 이어보기 효과)

### 5.4 기간 필터 (Date Filter)

**제공 프리셋** (메인 화면 상단 칩 형태):

| 프리셋 | DateFilter 값 |
|--------|---------------|
| 전체 | `All` |
| 최근 1주일 | `LastNDays(7)` |
| 최근 1개월 | `LastNDays(30)` |
| 최근 6개월 | `LastNDays(180)` |
| 최근 1년 | `LastNDays(365)` |
| 올해 | `YearRange(currentYear, currentYear)` |
| 작년 | `YearRange(currentYear-1, currentYear-1)` |
| 사용자 지정 | `Custom(...)` 또는 `YearRange(...)` |

**저장 정책**:
- 메인 화면에서 선택한 필터는 ViewModel의 `StateFlow`에 보관 (앱 세션 동안 유지)
- 설정 화면의 "기본 기간 필터"는 DataStore에 영구 저장 → 앱 재실행 시 복원

**사용자 지정 다이얼로그**:
- **연도 범위 모드**: 시작/끝 연도 NumberPicker (1년 단위)
- **상세 날짜 모드**: `DatePickerDialog` (Material 3)로 시작일~종료일 선택
- 미리보기: "이 기간에 영상 N개" 표시 (`countVideosInRange` 호출)

**Empty State 처리**:
- 필터 결과가 0개 → SnackBar로 "이 기간에 영상이 없습니다" + "전체에서 보기" 버튼

**채널별 오버라이드** (확장 옵션):
- 채널 카드 길게 누르기 → "이 채널 기본 기간 설정" → ChannelEntity에 `defaultFilterType` 추가 (선택 구현)


**VideoPlayer 구현**:
```kotlin
object VideoPlayer {
    fun play(context: Context, videoId: String, targetPackage: String?) {
        val url = "https://www.youtube.com/watch?v=$videoId"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // 해당 앱이 설치되어 있지 않으면 시스템 선택
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
```

**지원 패키지명**:
| 앱 | 패키지명 | 광고 차단 |
|----|----------|-----------|
| YouTube | `com.google.android.youtube` | ❌ (Premium 시 ✅) |
| Brave Browser | `com.brave.browser` | ✅ (내장 Shields) |
| NewPipe | `org.schabi.newpipe` | ✅ |
| 기본 브라우저 | `null` | 브라우저별 |

---

## 6. UI 화면 명세

### 6.1 ChannelListScreen (메인)

**레이아웃**: 상단 필터 영역 + LazyVerticalGrid (2~3 columns) + 우하단 FAB

**구성 요소**:
- TopAppBar
  - 제목: "내 채널"
  - 우상단 액션: 새로고침 아이콘, 설정 아이콘
- **재생 모드 영역 (TopAppBar 바로 아래)**
  - SegmentedButton 3개: `🔀 랜덤` / `🆕 최신순` / `⏳ 오래된 순`
  - 선택 시 즉시 ViewModel state 갱신
- **기간 필터 영역**
  - `LazyRow`로 가로 스크롤 칩 (FilterChip)
  - 칩 목록: `전체`, `1주`, `1개월`, `6개월`, `1년`, `올해`, `작년`, `직접 설정...`
  - 현재 선택된 칩은 강조 표시
  - 우측에 작은 텍스트로 "영상 N개" (현재 필터의 전체 매칭 개수)
- **채널 카드 그리드**
  - 채널 썸네일 (정사각형, 둥근 모서리)
  - 채널명 (하단)
  - 영상 개수 — **현재 필터 기준** 개수로 표시 (예: "1년 내 23개")
  - 순차 모드일 때: 진행률 표시 (예: "12/45 시청")
- **우하단 FAB (Extended Floating Action Button)**
  - 라벨: `전체 채널에서 재생` + 아이콘
  - 탭 → `PlayScope.AllChannels`로 현재 모드/필터 적용해 다음 영상 재생
  - 길게 누르기: 진행 상태 리셋 ("처음부터 다시")
- Pull-to-refresh로 시트 재동기화
- 빈 상태: "설정에서 Google Sheets ID를 입력해주세요" CTA

**인터랙션**:
- 모드 SegmentedButton **탭**: 재생 모드 변경 → 다음 재생부터 즉시 적용
- 필터 칩 **탭**: 필터 변경 → 모든 채널 카드의 영상 개수/진행률 즉시 갱신
- 채널 카드 **탭**: `PlayScope.SingleChannel`로 현재 모드/필터 적용해 다음 영상 재생
- 채널 카드 **길게 누르기**: 메뉴
  - 영상 목록 새로고침
  - 일시 비활성화
  - **이 채널 순차 재생 진행 상태 리셋** (NEWEST/OLDEST 모드일 때)
- FAB **탭**: 전체 채널 풀에서 다음 영상 재생
- FAB **길게 누르기**: 전체 채널 순차 재생 진행 상태 리셋

**DateFilterDialog**:
- 세그먼트 컨트롤: `연도 범위` ↔ `상세 날짜`
- 연도 범위: 시작 연도 NumberPicker + 종료 연도 NumberPicker
- 상세 날짜: 시작 DatePicker + 종료 DatePicker
- 하단: "이 기간에 영상 N개" 실시간 표시
- 버튼: `취소`, `적용`

**EndOfSequence SnackBar**:
- 순차 재생 모드에서 다 본 경우 표시
- 메시지: "이 조건의 영상을 모두 봤습니다"
- 액션: `처음부터 다시` (해당 세션 리셋 후 재시도)

### 6.2 SettingsScreen

**섹션 1: Google Sheets**
- Sheet ID 입력 (TextField)
- "테스트" 버튼: CSV 가져와서 채널 개수 표시
- 도움말: "시트 URL 중 `/d/`와 `/edit` 사이의 문자열"

**섹션 2: 재생 앱**
- RadioGroup:
  - YouTube 앱
  - Brave 브라우저
  - NewPipe
  - 매번 선택 (시스템 chooser)
- 선택한 앱이 설치되지 않은 경우 경고 표시

**섹션 3: 동기화**
- 자동 동기화 간격 (Slider: 1~72시간)
- "지금 모든 채널 영상 새로고침" 버튼

**섹션 4: 재생 옵션**
- "최근 N개 영상 제외" (Slider: 0~50)
- **기본 재생 모드** (앱 시작 시 적용될 기본값)
  - 라디오: 랜덤 / 최신순 / 오래된 순
- **기본 기간 필터** (앱 시작 시 적용될 기본값)
  - 드롭다운: 전체 / 최근 1주 / 1개월 / 6개월 / 1년 / 사용자 지정
  - 사용자 지정 선택 시 → 연도 범위 또는 날짜 범위 입력
- **순차 재생 진행 상태 전체 리셋** 버튼 (모든 세션 삭제)

**섹션 5: 정보**
- 등록 채널 수
- 캐시된 영상 총 개수
- 마지막 동기화 시각

---

## 7. API 키 관리

### 7.1 local.properties (Git 제외)
```properties
YOUTUBE_API_KEY=AIzaSy...
```

### 7.2 build.gradle.kts
```kotlin
android {
    defaultConfig {
        val props = Properties().apply {
            load(rootProject.file("local.properties").inputStream())
        }
        buildConfigField(
            "String",
            "YOUTUBE_API_KEY",
            "\"${props.getProperty("YOUTUBE_API_KEY") ?: ""}\""
        )
    }
    buildFeatures {
        buildConfig = true
    }
}
```

### 7.3 사용
```kotlin
val apiKey = BuildConfig.YOUTUBE_API_KEY
```

> ⚠️ **주의**: API 키가 APK에 포함되므로, 배포하지 않는 개인용에 한해 안전. Google Cloud Console에서 키에 Android 앱 패키지 + SHA-1 제한을 걸어두면 더 안전.

---

## 8. 권한 (AndroidManifest.xml)

```xml
<uses-permission android:name="android.permission.INTERNET" />

<!-- Android 11+ 패키지 가시성 (외부 앱 존재 확인용) -->
<queries>
    <package android:name="com.google.android.youtube" />
    <package android:name="com.brave.browser" />
    <package android:name="org.schabi.newpipe" />
    <intent>
        <action android:name="android.intent.action.VIEW" />
        <data android:scheme="https" />
    </intent>
</queries>
```

---

## 9. 개발 단계 (Claude Code 작업 순서 제안)

이 순서대로 진행하면 단계별로 동작 확인하면서 진행 가능:

### Phase 1: 프로젝트 셋업
1. Android Studio에서 Empty Compose Activity 프로젝트 생성
2. 의존성 추가, BuildConfig 설정
3. `local.properties`에 API 키 추가
4. 권한 및 `<queries>` 추가

### Phase 2: YouTube API 연동 (검증용)
1. Retrofit 인터페이스 + DTO 작성
2. MainActivity에서 하드코딩 채널 ID로 영상 목록 가져와 Logcat 출력
3. ✅ 검증: 영상 제목 50개가 로그에 찍히는지

### Phase 3: 랜덤 재생 인터페이스
1. `VideoPlayer.kt` 작성
2. 가져온 영상 중 랜덤 1개 선택해 Brave로 인텐트
3. ✅ 검증: Brave에서 영상이 재생되는지

### Phase 4: Room DB 구축
1. Entity, DAO, Database 작성
2. ChannelRepository 작성 (sync 메서드 포함)
3. ✅ 검증: 채널 정보가 DB에 저장되는지

### Phase 5: Google Sheets 연동
1. CSV 다운로드 + 파싱
2. `ChannelUrlParser` 작성 (4가지 URL 형식 처리)
3. 시트 → API 조회 → DB 저장 전체 플로우
4. ✅ 검증: 시트에 URL 추가하면 DB에 채널 들어오는지

### Phase 6: UI 구현
1. ChannelListScreen (Compose)
2. ChannelListViewModel
3. Navigation 셋업
4. ✅ 검증: 그리드가 보이고 탭하면 재생되는지

### Phase 7: 기간 필터 기능
1. `DateFilter` sealed class + `toMillisRange()` 작성
2. `VideoEntity`에 `publishedAtMillis` 컬럼 추가 + 마이그레이션 (또는 DB 버전 올리고 fallback to destructive)
3. `VideoDao`에 범위 쿼리 메서드 추가 (`getChannelVideos`, `countVideos` 등)
4. `DateFilterChips` 컴포저블 (가로 스크롤 FilterChip)
5. `DateFilterDialog` 컴포저블 (연도 범위 / 날짜 범위)
6. ViewModel에 `currentFilter: StateFlow<DateFilter>` 추가, 채널 카드 개수 표시도 필터 반영
7. ✅ 검증: 칩 선택 시 카드 개수 갱신 + 필터 적용 후 랜덤 재생 시 해당 기간 영상만 나오는지

### Phase 8: 재생 범위 (단일 / 전체)
1. `PlayScope` sealed class 작성
2. `VideoDao`에 `getAllChannelVideos`, `nextNewerFirstAll`, `nextOlderFirstAll` 등 전체 채널용 쿼리 추가
3. `ChannelListScreen`에 `PlayAllFab` 추가
4. ViewModel에서 FAB 탭 시 `PlayScope.AllChannels`로 재생
5. ✅ 검증: FAB 탭하면 등록된 모든 채널의 영상 중 하나가 재생되는지

### Phase 9: 재생 모드 (랜덤 / 최신 / 오래된)
1. `PlayMode` enum, `PickResult` sealed class 작성
2. `PlaybackSessionEntity` + `PlaybackSessionDao` + DB 버전 올리기
3. `VideoDao`에 `nextNewerFirst`, `nextOlderFirst` (단일/전체 각각) 쿼리 추가
4. `ChannelRepository.pickNextVideo` 통합 메서드 구현 (3축 통합)
5. `PlayModeSelector` 컴포저블 (SegmentedButton)
6. ViewModel에 `currentMode: StateFlow<PlayMode>` 추가
7. EndOfSequence / Empty 시 SnackBar 처리
8. 채널 카드에 순차 재생 진행률 표시
9. ✅ 검증:
   - 최신순 모드에서 같은 채널 연속 탭 → 점점 오래된 영상이 나오는지
   - 끝까지 봤을 때 "처음부터 다시" 안내 나오는지
   - 필터 변경 시 세션이 자동으로 새로 시작되는지

### Phase 10: 설정 화면
1. DataStore 설정
2. SettingsScreen
3. 재생 앱 선택, 시트 ID 입력 UI
4. 기본 재생 모드 + 기본 기간 필터 설정 UI
5. 전체 세션 리셋 버튼
6. ✅ 검증: 설정 변경 시 동작 변화 + 앱 재실행 시 기본값 복원

### Phase 11: 마무리
1. Pull-to-refresh
2. 에러 처리 (네트워크 오류, 시트 접근 실패, 필터 결과 0개, 시퀀스 끝 등)
3. 빈 상태 UI
4. 로딩 인디케이터

---

## 10. 알려진 제약 / 주의사항

### 10.1 YouTube API 한계
- **일일 무료 할당량 10,000 units** — 캐싱으로 회피
- **handle → channelId 변환은 신규 API** (`forHandle`), 일부 핸들 미지원 가능
- **비공개/멤버 전용 영상**은 가져와도 재생 불가

### 10.2 큰 채널 (10,000+ 영상)
- 초기 동기화에 수십 초 소요
- 백그라운드(`viewModelScope` + 진행률 표시) 필수

### 10.3 약관
- YouTube API 사용은 약관 준수 (영상 다운로드/광고 우회 시도 금지)
- 본 앱은 단순히 영상 URL을 외부 앱에 전달할 뿐 → 약관 위반 아님
- 사용자가 어떤 브라우저로 보는지는 사용자 선택의 영역

### 10.4 Google Sheets 공개 설정
- "링크 있는 모든 사람" 뷰어 권한 필요
- 비공개 시트는 OAuth 필요 (구현 복잡도 ↑) — 개인용은 공개로 충분

---

## 11. 향후 확장 아이디어 (참고용)

현재 범위 밖이지만 나중에 추가 가능:

- 재생 이력 기록 + "최근 본 영상 다시 안 뽑기"
- 채널 그룹화 (예: "공부", "휴식" 카테고리)
- 영상 길이 필터 (Shorts 제외 등)
- 위젯으로 홈 화면에서 바로 랜덤 재생
- Tasker/Shortcuts 연동

---

## 12. Claude Code에 전달할 핵심 요약

> 본 설계서는 PC의 Google Sheets에서 관리하는 유튜브 채널 목록을 안드로이드 앱에서 읽어와, 사용자가 영상을 무작위/최신순/오래된순으로 선택해 외부 앱(Brave/NewPipe/YouTube)에 인텐트로 전달하여 재생하는 개인용 앱이다. **세 가지 축으로 재생을 제어한다: (1) 재생 범위 — 단일 채널 또는 전체 등록 채널, (2) 재생 모드 — 랜덤/최신순/오래된순, (3) 기간 필터 — 전체/최근 N일/연도 범위/사용자 지정 날짜 범위.** 순차 재생(최신순/오래된순)은 `PlaybackSession` 테이블로 진행 상태를 추적하여 같은 조건으로 다시 들어오면 이어서 볼 수 있다. Kotlin + Jetpack Compose + Room + Retrofit 기반의 MVVM 아키텍처를 따른다. YouTube Data API v3을 사용하며 API 키는 `local.properties`로 관리한다. 광고 차단은 Brave/NewPipe 같은 외부 앱에 위임한다.

작업 시작 시 **Phase 1 → Phase 11** 순서대로 진행하고, 각 Phase 완료 후 검증 항목을 확인하라.
