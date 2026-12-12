<template>
  <el-dialog
    v-model="visible"
    class="game-preview-dialog"
    width="min(480px, 94vw)"
    :close-on-click-modal="false"
    destroy-on-close
  >
    <!-- 自定义头部：标题 + gameKey + 来源，便于确认正在预览的是哪一款游戏 -->
    <template #header>
      <div class="preview-header">
        <span class="preview-title" :title="game?.title || '-'">
          {{ game?.title || '游戏预览' }}
        </span>
        <div class="preview-meta">
          <span class="preview-key" :title="game?.gameKey || '-'">{{ game?.gameKey || '-' }}</span>
          <el-tag :type="gameSourceTypeTagType(game?.sourceType)" size="small" effect="plain">
            {{ gameSourceTypeText(game?.sourceType) }}
          </el-tag>
        </div>
      </div>
    </template>

    <div class="preview-stage">
      <!-- 移动视口模拟：游戏按触屏竖屏设计，全宽展开会布局错乱，故套一层设备框 -->
      <div class="device-frame">
        <iframe
          v-if="src"
          :src="src"
          class="preview-iframe"
          :title="`预览 ${game?.title || game?.gameKey || '游戏'}`"
          allow="autoplay; fullscreen"
          referrerpolicy="no-referrer"
        />
        <div v-else class="preview-empty">
          <el-icon class="preview-empty-icon"><Picture /></el-icon>
          <span class="preview-empty-text">暂无可玩地址，无法预览</span>
          <span class="preview-empty-tip">请确认游戏已上传成功，或改用「在新窗口打开」</span>
        </div>
      </div>
      <!-- 外链游戏的直链来自第三方站点，可能被 X-Frame-Options / frame-ancestors 拒绝内嵌 -->
      <el-alert
        v-if="isExternal && src"
        class="preview-alert"
        type="warning"
        :closable="false"
        show-icon
        title="外链游戏可能不允许内嵌预览，若画面空白请点击「在新窗口打开」"
      />
    </div>

    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
      <el-button type="primary" :disabled="!src" @click="handleOpenNewWindow">
        在新窗口打开
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed } from 'vue';
import { Picture } from '@element-plus/icons-vue';
import { gameSourceTypeTagType, gameSourceTypeText } from '@/constants/dict';

// v-model 控制显隐（与 BatchUploadDialog 同模式）；game 为列表行数据，读取 url 等字段
const visible = defineModel({ type: Boolean, default: false });

const props = defineProps({
  game: { type: Object, default: null },
});

const src = computed(() => (visible.value && props.game?.url ? props.game.url : ''));
const isExternal = computed(() => props.game?.sourceType === 2);

// 兜底路径：内嵌被拒（外链型常见）或需要更大视野时，用新窗口直接打开可玩地址
const handleOpenNewWindow = () => {
  if (!src.value) return;
  window.open(src.value, '_blank', 'noopener,noreferrer');
};
</script>

<style scoped>
.preview-header {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  padding-right: 24px; /* 给关闭按钮留位，避免标题与 × 重叠 */
}

.preview-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.preview-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.preview-key {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 舞台：设备框居中，上下留白让预览成为视觉焦点 */
.preview-stage {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 8px 0 4px;
}

/* 设备机身：墨色边框 + 圆角，内部 iframe 模拟手机屏幕 */
.device-frame {
  box-sizing: border-box;
  width: min(360px, 74vw);
  height: min(700px, 56vh);
  margin: 0 auto;
  padding: 10px;
  border-radius: 24px;
  background: var(--sidebar-bg);
  box-shadow: var(--shadow-dialog);
}

.preview-iframe {
  display: block;
  width: 100%;
  height: 100%;
  border: 0;
  border-radius: 16px;
  background: #fff;
}

.preview-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  height: 100%;
  border-radius: 16px;
  background: var(--bg-subtle);
  color: var(--text-secondary);
}

.preview-empty-icon {
  font-size: 36px;
  color: var(--text-muted);
}

.preview-empty-text {
  font-size: 14px;
  color: var(--text-body);
}

.preview-empty-tip {
  font-size: 12px;
  color: var(--text-muted);
  text-align: center;
  padding: 0 16px;
}

.preview-alert {
  width: min(360px, 74vw);
  margin: 0 auto;
}
</style>
