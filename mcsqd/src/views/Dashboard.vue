<script setup>
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts'
import request from '../api/request'

const loading = ref(false)
const data = ref(null)

// 图表 DOM 引用
const statusChartRef = ref(null)
const priorityChartRef = ref(null)
const agentChartRef = ref(null)
const responseChartRef = ref(null)
const ratingChartRef = ref(null)

// ECharts 实例
let statusChart = null
let priorityChart = null
let agentChart = null
let responseChart = null
let ratingChart = null

const STATUS_LABELS = { NEW: '新建', PROCESSING: '处理中', CLOSED: '已关闭' }
const PRIORITY_LABELS = { LOW: '低', MEDIUM: '中', HIGH: '高' }

async function fetchData() {
  loading.value = true
  try {
    const res = await request.get('/reports/dashboard-v2')
    data.value = res
    await nextTick()
    renderCharts()
  } catch { data.value = null }
  finally { loading.value = false }
}

function renderCharts() {
  if (!data.value) return

  // 状态分布饼图
  if (statusChartRef.value) {
    statusChart = echarts.init(statusChartRef.value)
    const statusData = Object.entries(data.value.statusCounts || {}).map(([k, v]) => ({
      name: STATUS_LABELS[k] || k, value: v
    }))
    statusChart.setOption({
      title: { text: '工单状态分布', left: 'center', textStyle: { fontSize: 14 } },
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      series: [{
        type: 'pie', radius: ['40%', '70%'], center: ['50%', '55%'],
        data: statusData,
        label: { formatter: '{b}\n{c}' },
        itemStyle: { borderRadius: 6 }
      }],
      color: ['#909399', '#e6a23c', '#67c23a']
    })
  }

  // 优先级分布饼图
  if (priorityChartRef.value) {
    priorityChart = echarts.init(priorityChartRef.value)
    const priorityData = Object.entries(data.value.priorityCounts || {}).map(([k, v]) => ({
      name: PRIORITY_LABELS[k] || k, value: v
    }))
    priorityChart.setOption({
      title: { text: '优先级分布', left: 'center', textStyle: { fontSize: 14 } },
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      series: [{
        type: 'pie', radius: ['40%', '70%'], center: ['50%', '55%'],
        data: priorityData,
        label: { formatter: '{b}\n{c}' },
        itemStyle: { borderRadius: 6 }
      }],
      color: ['#909399', '#e6a23c', '#f56c6c']
    })
  }

  // 客服工单处理量排行(柱状图)
  if (agentChartRef.value && data.value.agentRanking?.length) {
    agentChart = echarts.init(agentChartRef.value)
    const names = data.value.agentRanking.map(r => r.agentName)
    const counts = data.value.agentRanking.map(r => r.count)
    agentChart.setOption({
      title: { text: '客服工单处理量排行', left: 'center', textStyle: { fontSize: 14 } },
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: names, axisLabel: { fontSize: 12 } },
      yAxis: { type: 'value', name: '工单数' },
      series: [{
        type: 'bar', data: counts, barWidth: '40%',
        itemStyle: { color: '#409eff', borderRadius: [4, 4, 0, 0] },
        label: { show: true, position: 'top' }
      }]
    })
  }

  // 平均首次响应时间(折线图)
  if (responseChartRef.value && data.value.dailyAvgResponse?.length) {
    responseChart = echarts.init(responseChartRef.value)
    const dates = data.value.dailyAvgResponse.map(r => r.date)
    const mins = data.value.dailyAvgResponse.map(r => r.avgMinutes?.toFixed(1) || 0)
    responseChart.setOption({
      title: { text: '平均首次响应时间(分钟)', left: 'center', textStyle: { fontSize: 14 } },
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: dates, axisLabel: { fontSize: 11, rotate: 30 } },
      yAxis: { type: 'value', name: '分钟' },
      series: [{
        type: 'line', data: mins, smooth: true,
        lineStyle: { color: '#67c23a', width: 2 },
        itemStyle: { color: '#67c23a' },
        areaStyle: { color: 'rgba(103,194,58,0.15)' }
      }]
    })
  }

  // 满意度评分分布(饼图)
  if (ratingChartRef.value && data.value.ratingDistribution?.length) {
    ratingChart = echarts.init(ratingChartRef.value)
    const ratingData = data.value.ratingDistribution.map(r => ({
      name: r.rating + '星', value: r.count
    }))
    ratingChart.setOption({
      title: { text: '满意度评分分布', left: 'center', textStyle: { fontSize: 14 } },
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      series: [{
        type: 'pie', radius: ['40%', '70%'], center: ['50%', '55%'],
        data: ratingData,
        label: { formatter: '{b}\n{c}' },
        itemStyle: { borderRadius: 6 }
      }],
      color: ['#f56c6c', '#e6a23c', '#909399', '#95d475', '#67c23a']
    })
  }
}

// 导出 Excel
function exportExcel() {
  // 直接用 window.open 下载,后端会返回 xlsx 文件
  const url = '/api/reports/export'
  const token = localStorage.getItem('token')
  // 用 fetch 下载(带 auth header)
  fetch(url, { headers: { Authorization: `Bearer ${token}` } })
    .then(res => res.blob())
    .then(blob => {
      const a = document.createElement('a')
      a.href = URL.createObjectURL(blob)
      a.download = 'tickets.xlsx'
      a.click()
      URL.revokeObjectURL(a.href)
    })
    .catch(() => alert('导出失败'))
}

// 窗口 resize 时重绘图表
function handleResize() {
  statusChart?.resize()
  priorityChart?.resize()
  agentChart?.resize()
  responseChart?.resize()
  ratingChart?.resize()
}

onMounted(() => {
  fetchData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  statusChart?.dispose()
  priorityChart?.dispose()
  agentChart?.dispose()
  responseChart?.dispose()
  ratingChart?.dispose()
})
</script>

<template>
  <div class="page-wrapper">
    <div class="page-card">
      <div class="page-header">
        <h2 class="page-title">数据看板</h2>
        <el-button type="success" plain @click="exportExcel">导出 Excel</el-button>
      </div>

      <div v-loading="loading">
        <!-- 统计卡片 -->
        <div v-if="data" class="stat-cards">
          <div class="stat-card">
            <div class="stat-value">{{ data.total }}</div>
            <div class="stat-label">工单总量</div>
          </div>
          <div class="stat-card">
            <div class="stat-value">{{ data.todayNewCount }}</div>
            <div class="stat-label">今日新增</div>
          </div>
          <div class="stat-card">
            <div class="stat-value">{{ data.closedCount }}</div>
            <div class="stat-label">已关闭</div>
          </div>
          <div class="stat-card">
            <div class="stat-value">{{ data.statusCounts?.PROCESSING || 0 }}</div>
            <div class="stat-label">处理中</div>
          </div>
        </div>

        <!-- 图表区域 -->
        <div class="chart-row">
          <div class="chart-card">
            <div ref="statusChartRef" class="chart-container"></div>
          </div>
          <div class="chart-card">
            <div ref="priorityChartRef" class="chart-container"></div>
          </div>
        </div>

        <div class="chart-row">
          <div class="chart-card">
            <div ref="agentChartRef" class="chart-container"></div>
          </div>
          <div class="chart-card">
            <div ref="responseChartRef" class="chart-container"></div>
          </div>
        </div>

        <div class="chart-row">
          <div class="chart-card chart-card-half">
            <div ref="ratingChartRef" class="chart-container"></div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.page-header .page-title { margin: 0; }

.stat-cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 24px; }
.stat-card {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: #fff; border-radius: 8px; padding: 20px; text-align: center;
  box-shadow: 0 2px 8px rgba(102, 126, 234, 0.3);
}
.stat-card:nth-child(2) { background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%); }
.stat-card:nth-child(3) { background: linear-gradient(135deg, #4facfe 0%, #00f2fe 100%); }
.stat-card:nth-child(4) { background: linear-gradient(135deg, #43e97b 0%, #38f9d7 100%); }
.stat-value { font-size: 32px; font-weight: 700; }
.stat-label { font-size: 13px; opacity: 0.9; margin-top: 4px; }

.chart-row { display: grid; grid-template-columns: repeat(2, 1fr); gap: 16px; margin-bottom: 16px; }
.chart-card {
  background: #fff; border: 1px solid #ebeef5; border-radius: 8px; padding: 16px;
  box-shadow: 0 1px 4px rgba(0,0,0,0.04);
}
.chart-card-half { grid-column: span 1; max-width: 50%; margin: 0 auto; }
.chart-container { width: 100%; height: 320px; }
</style>
