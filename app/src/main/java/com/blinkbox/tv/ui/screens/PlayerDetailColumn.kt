package com.blinkbox.tv.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.HistoryEntry
import com.blinkbox.tv.model.MediaDetail
import com.blinkbox.tv.model.MediaItem
import com.blinkbox.tv.ui.theme.AccentPalette

@Composable
internal fun PlayerDetailColumn(
    modifier: Modifier,
    playerSkin: PlayerSkin,
    item: MediaItem,
    detail: MediaDetail?,
    isFavorite: Boolean,
    accent: AccentPalette,
    isLive: Boolean,
    episodes: List<Episode>,
    groups: List<String>,
    groupIndex: Int,
    index: Int,
    episodesDescending: Boolean,
    danmakuEnabled: Boolean,
    sourceCandidates: List<MediaItem>,
    sourceSearching: Boolean,
    sessionPositions: Map<String, Pair<Long, Long>>,
    resumeSnapshot: HistoryEntry?,
    startPositionMs: Long,
    playPosition: Int,
    playDuration: Int,
    resumeDismissed: Boolean,
    currentEpisode: Episode?,
    player: ExoPlayer,
    onToggleFavorite: () -> Unit,
    onFindSources: () -> Unit,
    onSwitchSource: (MediaItem, String?, Int, Long) -> Unit,
    jumpToGroup: (Int) -> Unit,
    playEpisode: (Episode, Long) -> Unit,
    onShowSynopsis: () -> Unit,
    onDismissResume: () -> Unit,
    onResumeEpisode: (Int, Long) -> Unit,
    onToggleDanmaku: () -> Unit,
    onOpenCast: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleOrder: () -> Unit,
    onSelectEpisode: (Int) -> Unit,
) {
    val scope = PlayerDetailScope(
        playerSkin = playerSkin, item = item,
        detail = detail, isFavorite = isFavorite,
        accent = accent, isLive = isLive,
        episodes = episodes, groups = groups,
        groupIndex = groupIndex, index = index,
        episodesDescending = episodesDescending, danmakuEnabled = danmakuEnabled,
        sourceCandidates = sourceCandidates, sourceSearching = sourceSearching,
        sessionPositions = sessionPositions, resumeSnapshot = resumeSnapshot,
        startPositionMs = startPositionMs, playPosition = playPosition,
        playDuration = playDuration, resumeDismissed = resumeDismissed,
        currentEpisode = currentEpisode, player = player,
        onToggleFavorite = onToggleFavorite, onFindSources = onFindSources,
        onSwitchSource = onSwitchSource, jumpToGroup = jumpToGroup,
        playEpisode = playEpisode, onShowSynopsis = onShowSynopsis,
        onDismissResume = onDismissResume, onResumeEpisode = onResumeEpisode,
        onToggleDanmaku = onToggleDanmaku, onOpenCast = onOpenCast,
        onOpenSettings = onOpenSettings, onToggleOrder = onToggleOrder,
        onSelectEpisode = onSelectEpisode,
    )
    PlayerDetailColumnView(modifier = modifier, scope = scope)
}

@Composable
private fun PlayerDetailColumnView(modifier: Modifier, scope: PlayerDetailScope) {
    Column(modifier) {
        // 信息卡
        scope.InfoCardSection()

        // 续播提示（来自历史记录，仅从详情页进入且从头播放时显示）
        scope.ResumeBannerSection()

        Spacer(Modifier.height(16.dp))

        // 主操作：图标 + 文案，等距排布
        scope.MainActionSection()

        // 换源候选
        scope.SourceCandidateSection()

        // 线路切换（放在播放列表上方，即使只有一条线路也显示）
        scope.LineGroupSection()

        // ── 播放列表 ──────────────────────────────────
        scope.PlaylistHeaderSection()

        // 剧集（4 列网格，支持正序/倒序）
        scope.EpisodeGridSection()
    }
}
