<template>
  <div class="page-container">
    <h1 class="sr-only">运行日志</h1>
    <!-- 说明卡片：与登录/审计日志区分，明确本表读取服务端 logback 文件，非业务库表 -->
    <el-alert title="运行日志" type="info" :closable="false" show-icon>
      <template #default>
        读取服务端 logback 落盘文件（按天滚动，保留 30
        天）用于在线排障，替代登录日志/审计日志之外的运行时视角。
        支持按日期、级别、平台、渠道与关键字过滤，返回最后若干条匹配。
      </template>
    </el-alert>

    <div class="filter-container">
      <el-form :inline="true" :model="query" @keyup.enter="handleSearch">
        <el-form-item label="日期">
          <el-date-picker
            v-model="query.date"
            type="date"
            placeholder="选择日期"
            value-format="YYYY-MM-DD"
            :disabled-date="disabledDate"
            style="width: 150px"
          />
        </el-form-item>

        <el-form-item label="级别">
          <el-select v-model="query.level" placeholder="全部级别" clearable style="width: 120px">
            <el-option v-for="item in LEVEL_OPTIONS" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>

        <el-form-item label="平台">
          <el-select v-model="query.platform" placeholder="全部平台" clearable style="width: 130px">
            <el-option
              v-for="item in LOGIN_PLATFORM_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="渠道">
          <el-select v-model="query.channel" placeholder="全部渠道" clearable style="width: 130px">
            <el-option
              v-for="item in LOGIN_APP_CHANNEL_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="logger 或消息体"
            clearable
            style="width: 200px"
          />
        </el-form-item>

        <el-form-item label="条数">
          <el-input-number
            v-model="query.tail"
            :min="1"
            :max="2000"
            :step="100"
            style="width: 130px"
          />
        </el-form-item>

        <el-form-item class="filter-end">
          <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 结果元信息：实际读取文件与匹配/扫描规模，截断时给出提示 -->
    <div v-if="meta.file" class="log-meta">
      <span class="log-meta__item">文件：{{ meta.file }}</span>
      <span class="log-meta__item">匹配 {{ meta.matched }} 条</span>
      <span class="log-meta__item">扫描 {{ meta.scanned }} 行</span>
      <el-tag v-if="meta.truncated" type="warning" size="small">结果已截断，请缩小范围</el-tag>
    </div>

    <!-- 数据表格（只读：运行日志仅查询，不提供新增/编辑/删除） -->
    <div class="table-card">
      <div v-if="listError" class="list-error">
        <span>运行日志加载失败，请检查网络后重试</span>
        <el-button size="small" @click="fetchData">重试</el-button>
      </div>
      <el-table
        v-else
        v-loading="loading"
        :data="logList"
        fit
        highlight-current-row
        aria-label="运行日志列表"
      >
        <el-table-column prop="time" label="时间" width="170" />
        <el-table-column label="级别" width="80">
          <template #default="{ row }">
            <el-tag :type="levelTagType(row.level)" size="small" effect="light">
              {{ row.level }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="thread" label="线程" width="150" show-overflow-tooltip />
        <el-table-column prop="requestId" label="request_id" width="170" show-overflow-tooltip />
        <el-table-column label="平台" width="90">
          <template #default="{ row }">{{ loginPlatformText(row.platform) }}</template>
        </el-table-column>
        <el-table-column label="渠道" width="80">
          <template #default="{ row }">{{ loginAppChannelText(row.appChannel) }}</template>
        </el-table-column>
        <el-table-column prop="appVersion" label="版本" width="90" show-overflow-tooltip />
        <el-table-column prop="networkType" label="网络" width="80" />
        <el-table-column prop="logger" label="Logger" width="230" show-overflow-tooltip />
        <el-table-column label="消息" min-width="360">
          <template #default="{ row }">
            <span class="log-message">{{ row.message }}</span>
          </template>
        </el-table-column>
        <template #append>
          <span class="sr-only">运行日志列表</span>
        </template>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue';
import dayjs from 'dayjs';
import { getSystemLogs } from '@/api/systemLog';
import {
  LOGIN_PLATFORM_OPTIONS,
  LOGIN_APP_CHANNEL_OPTIONS,
  loginPlatformText,
  loginAppChannelText,
} from '@/constants/dict';

// 级别取值与 logback 输出一致（%-5level）
const LEVEL_OPTIONS = ['ERROR', 'WARN', 'INFO', 'DEBUG', 'TRACE'];

const levelTagType = (level) => {
  const map = { ERROR: 'danger', WARN: 'warning', INFO: 'info', DEBUG: 'info', TRACE: 'info' };
  return map[level] || 'info';
};

const logList = ref([]);
const loading = ref(false);
const listError = ref(false);
const meta = ref({ file: '', matched: 0, scanned: 0, truncated: false });

const defaultQuery = () => ({
  date: dayjs().format('YYYY-MM-DD'),
  level: null,
  platform: null,
  channel: null,
  keyword: '',
  tail: 500,
});
const query = reactive(defaultQuery());

// 日志只读历史，不允许选未来日期
const disabledDate = (date) => date.getTime() > Date.now();

async function fetchData() {
  loading.value = true;
  listError.value = false;
  try {
    const params = {
      date: query.date || undefined,
      level: query.level || undefined,
      platform: query.platform || undefined,
      channel: query.channel || undefined,
      keyword: query.keyword?.trim() || undefined,
      tail: query.tail,
    };
    const data = await getSystemLogs(params);
    logList.value = data?.records || [];
    meta.value = {
      file: data?.file || '',
      matched: data?.matched || 0,
      scanned: data?.scanned || 0,
      truncated: Boolean(data?.truncated),
    };
  } catch {
    listError.value = true;
    logList.value = [];
    meta.value = { file: '', matched: 0, scanned: 0, truncated: false };
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  fetchData();
}

function resetSearch() {
  Object.assign(query, defaultQuery());
  fetchData();
}

onMounted(() => {
  fetchData();
});
</script>

<style scoped>
.log-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
  margin-bottom: 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.log-message {
  display: block;
  max-height: 5em;
  overflow: hidden;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  line-height: 1.4;
  white-space: pre-wrap;
  word-break: break-all;
  color: var(--el-text-color-primary);
}
</style>
