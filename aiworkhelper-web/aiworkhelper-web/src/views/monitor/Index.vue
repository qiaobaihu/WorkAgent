<template>
  <div class="monitor-page">
    <div class="monitor-header">
      <div>
        <h2>系统监控</h2>
        <p>Actuator / Micrometer</p>
      </div>
      <el-button type="primary" :loading="loading" @click="loadMetrics">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>

    <el-row :gutter="16">
      <el-col v-for="card in metricCards" :key="card.key" :xs="24" :sm="12" :lg="6">
        <el-card class="metric-card" shadow="never">
          <div class="metric-card-content">
            <div class="metric-icon" :class="card.type">
              <el-icon :size="24">
                <component :is="card.icon" />
              </el-icon>
            </div>
            <div>
              <div class="metric-value">{{ card.value }}</div>
              <div class="metric-label">{{ card.label }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="monitor-section">
      <el-col :xs="24" :lg="12">
        <el-card shadow="never">
          <template #header>
            <div class="section-title">
              <span>关键指标</span>
              <el-tag size="small" type="info">{{ lastRefreshText }}</el-tag>
            </div>
          </template>
          <el-table :data="metricRows" size="small" border>
            <el-table-column prop="label" label="指标" min-width="150" />
            <el-table-column prop="value" label="数值" min-width="120" />
            <el-table-column prop="unit" label="单位" width="90" />
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card shadow="never">
          <template #header>
            <div class="section-title">
              <span>健康检查</span>
              <el-tag :type="healthStatus === 'UP' ? 'success' : 'danger'" size="small">
                {{ healthStatus || 'UNKNOWN' }}
              </el-tag>
            </div>
          </template>
          <div class="health-list">
            <div v-for="item in healthRows" :key="item.name" class="health-item">
              <span>{{ item.name }}</span>
              <el-tag :type="item.status === 'UP' ? 'success' : 'danger'" size="small">
                {{ item.status }}
              </el-tag>
            </div>
          </div>
          <el-empty v-if="healthRows.length === 0" description="暂无健康组件数据" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Connection, Cpu, Monitor, Refresh, Timer } from '@element-plus/icons-vue'
import { getHealth, getMetric, type ActuatorHealth, type ActuatorMetric } from '@/api/monitor'

interface MetricRow {
  key: string
  label: string
  value: string
  unit: string
}

const loading = ref(false)
const health = ref<ActuatorHealth | null>(null)
const metrics = ref<Record<string, ActuatorMetric>>({})
const lastRefreshAt = ref(0)

const metricNames = [
  'process.uptime',
  'jvm.memory.used',
  'jvm.memory.max',
  'jvm.threads.live',
  'system.cpu.usage',
  'http.server.requests'
]

const getMeasurement = (name: string, statistic = 'VALUE') => {
  const metric = metrics.value[name]
  const measurement = metric?.measurements.find(item => item.statistic === statistic)
  return measurement?.value ?? 0
}

const formatBytes = (value: number) => {
  if (!Number.isFinite(value) || value <= 0) return '0 MB'
  return `${(value / 1024 / 1024).toFixed(1)} MB`
}

const formatSeconds = (value: number) => {
  if (!Number.isFinite(value) || value <= 0) return '0s'
  const hours = Math.floor(value / 3600)
  const minutes = Math.floor((value % 3600) / 60)
  if (hours > 0) return `${hours}h ${minutes}m`
  return `${minutes}m`
}

const formatPercent = (value: number) => {
  if (!Number.isFinite(value) || value <= 0) return '0%'
  return `${(value * 100).toFixed(1)}%`
}

const formatNumber = (value: number) => {
  if (!Number.isFinite(value)) return '0'
  return value.toFixed(value >= 10 ? 0 : 2)
}

const healthStatus = computed(() => health.value?.status || '')

const memoryUsageText = computed(() => {
  const used = getMeasurement('jvm.memory.used')
  const max = getMeasurement('jvm.memory.max')
  if (!max) return formatBytes(used)
  return `${formatBytes(used)} / ${formatBytes(max)}`
})

const httpRequestCount = computed(() => getMeasurement('http.server.requests', 'COUNT'))
const httpMaxTime = computed(() => getMeasurement('http.server.requests', 'MAX'))

const metricCards = computed(() => [
  {
    key: 'health',
    label: '服务状态',
    value: healthStatus.value || 'UNKNOWN',
    icon: Monitor,
    type: healthStatus.value === 'UP' ? 'success' : 'danger'
  },
  {
    key: 'memory',
    label: 'JVM 内存',
    value: memoryUsageText.value,
    icon: Cpu,
    type: 'primary'
  },
  {
    key: 'requests',
    label: 'HTTP 请求数',
    value: formatNumber(httpRequestCount.value),
    icon: Connection,
    type: 'warning'
  },
  {
    key: 'uptime',
    label: '运行时长',
    value: formatSeconds(getMeasurement('process.uptime')),
    icon: Timer,
    type: 'info'
  }
])

const metricRows = computed<MetricRow[]>(() => [
  {
    key: 'memory-used',
    label: 'JVM 已用内存',
    value: formatBytes(getMeasurement('jvm.memory.used')),
    unit: 'bytes'
  },
  {
    key: 'memory-max',
    label: 'JVM 最大内存',
    value: formatBytes(getMeasurement('jvm.memory.max')),
    unit: 'bytes'
  },
  {
    key: 'threads-live',
    label: 'JVM 活跃线程',
    value: formatNumber(getMeasurement('jvm.threads.live')),
    unit: 'count'
  },
  {
    key: 'cpu',
    label: '系统 CPU 使用率',
    value: formatPercent(getMeasurement('system.cpu.usage')),
    unit: '%'
  },
  {
    key: 'http-count',
    label: 'HTTP 请求总数',
    value: formatNumber(httpRequestCount.value),
    unit: 'count'
  },
  {
    key: 'http-max',
    label: 'HTTP 最大耗时',
    value: formatNumber(httpMaxTime.value),
    unit: 'seconds'
  }
])

const healthRows = computed(() => {
  return Object.entries(health.value?.components || {}).map(([name, component]) => ({
    name,
    status: component.status
  }))
})

const lastRefreshText = computed(() => {
  if (!lastRefreshAt.value) return '未刷新'
  return new Date(lastRefreshAt.value).toLocaleTimeString()
})

const loadMetrics = async () => {
  loading.value = true
  try {
    const [healthResult, ...metricResults] = await Promise.all([
      getHealth(),
      ...metricNames.map(name => getMetric(name).catch(() => null))
    ])

    health.value = healthResult
    metrics.value = metricResults.reduce<Record<string, ActuatorMetric>>((acc, metric, index) => {
      if (metric) {
        acc[metricNames[index]] = metric
      }
      return acc
    }, {})
    lastRefreshAt.value = Date.now()
  } catch (error) {
    ElMessage.error('监控数据加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadMetrics()
})
</script>

<style scoped>
.monitor-page {
  padding: 0;
}

.monitor-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.monitor-header h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 600;
  color: #1f2d3d;
}

.monitor-header p {
  margin: 4px 0 0;
  color: #7a8494;
}

.metric-card {
  margin-bottom: 16px;
  border-radius: 6px;
}

.metric-card-content {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: 72px;
}

.metric-icon {
  display: flex;
  width: 46px;
  height: 46px;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  color: #fff;
}

.metric-icon.primary {
  background: #409eff;
}

.metric-icon.success {
  background: #67c23a;
}

.metric-icon.warning {
  background: #e6a23c;
}

.metric-icon.info {
  background: #909399;
}

.metric-icon.danger {
  background: #f56c6c;
}

.metric-value {
  max-width: 190px;
  overflow-wrap: anywhere;
  font-size: 20px;
  font-weight: 600;
  color: #1f2d3d;
}

.metric-label {
  margin-top: 4px;
  font-size: 13px;
  color: #7a8494;
}

.monitor-section {
  margin-top: 8px;
}

.section-title,
.health-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.health-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.health-item {
  padding: 10px 0;
  border-bottom: 1px solid #edf0f5;
}

.health-item:last-child {
  border-bottom: 0;
}
</style>
