<script setup>
import { computed, ref } from 'vue'
import { Activity, MapPin, Server } from 'lucide-vue-next'
import room1 from '../../../assets/room-1.png'
import room2 from '../../../assets/room-2.png'
import room3 from '../../../assets/room-3.png'
import room4 from '../../../assets/room-4.png'
import roomLoop from '../../../assets/room-loop.mp4'

const activeRegionId = ref('north')

const regions = [
  {
    id: 'north',
    name: '华北节点 · 天津 / 济南',
    x: 245,
    y: 108,
    latency: '11 ms',
    pue: '1.16',
    gpus: 'RTX 5090 / Tesla T4',
    avail: '40 卡空闲',
  },
  {
    id: 'east',
    name: '华东节点 · 上海',
    x: 288,
    y: 165,
    latency: '9 ms',
    pue: '1.18',
    gpus: 'H100 SXM / A100',
    avail: '18 卡空闲',
  },
  {
    id: 'southwest',
    name: '西南节点 · 成都',
    x: 158,
    y: 178,
    latency: '18 ms',
    pue: '1.12',
    gpus: 'RTX 4090 / 5090',
    avail: '26 卡空闲',
  },
  {
    id: 'south',
    name: '华南节点 · 深圳',
    x: 242,
    y: 226,
    latency: '12 ms',
    pue: '1.20',
    gpus: 'H100 / L40S',
    avail: '14 卡空闲',
  },
]

const currentRegion = computed(
  () => regions.find((r) => r.id === activeRegionId.value) || regions[0]
)

const gallery = [
  { src: room2, title: '液冷 / 高密 GPU 托盘', zone: '华东 · 上海' },
  { src: room3, title: '全光骨干汇聚配线', zone: '西南 · 成都' },
  { src: room4, title: '多城节点统管视图', zone: '华北 · 天津' },
]
</script>

<template>
  <section class="network" aria-label="全国多城算力节点网络">
    <div class="wrap">
      <div class="net-head">
        <h2>多城算力拓扑与实时节点网络</h2>
        <p>点击地图节点切换查看各地集群延迟、PUE 能效与空闲卡型，低延迟就近调度。</p>
      </div>

      <div class="net-grid">
        <div class="topo-card">
          <div class="topo-card__top">
            <span class="topo-title">
              <Server :size="15" />
              WeaveCompute 骨干节点分布
            </span>
            <span class="topo-online">
              <i aria-hidden="true" />
              4 大区域全量在线
            </span>
          </div>

          <div class="topo-map-wrap">
            <svg viewBox="0 0 420 280" class="topo-svg" aria-label="算力集群区域拓扑图">
              <defs>
                <radialGradient id="node-glow" cx="50%" cy="50%" r="50%">
                  <stop offset="0%" stop-color="#38BDF8" stop-opacity="0.45" />
                  <stop offset="100%" stop-color="#38BDF8" stop-opacity="0" />
                </radialGradient>
              </defs>

              <!-- Subtle coordinate rings -->
              <circle cx="220" cy="150" r="110" fill="none" stroke="rgba(148,163,184,0.12)" stroke-dasharray="4 6" />
              <circle cx="220" cy="150" r="68" fill="none" stroke="rgba(148,163,184,0.12)" stroke-dasharray="4 6" />

              <!-- Interconnect arcs -->
              <path d="M245 108 Q 285 130 288 165" fill="none" stroke="#3B82F6" stroke-width="1.6" stroke-opacity="0.55" />
              <path d="M245 108 Q 190 135 158 178" fill="none" stroke="#06B6D4" stroke-width="1.6" stroke-opacity="0.5" />
              <path d="M288 165 Q 275 205 242 226" fill="none" stroke="#3B82F6" stroke-width="1.6" stroke-opacity="0.55" />
              <path d="M158 178 Q 200 212 242 226" fill="none" stroke="#06B6D4" stroke-width="1.6" stroke-opacity="0.45" />

              <g
                v-for="r in regions"
                :key="r.id"
                class="map-node"
                :class="{ 'is-active': activeRegionId === r.id }"
                role="button"
                tabindex="0"
                :aria-label="r.name"
                @click="activeRegionId = r.id"
                @keydown.enter="activeRegionId = r.id"
              >
                <circle :cx="r.x" :cy="r.y" r="24" fill="url(#node-glow)" />
                <circle
                  :cx="r.x"
                  :cy="r.y"
                  :r="activeRegionId === r.id ? 9 : 6"
                  :fill="activeRegionId === r.id ? '#38BDF8' : '#3B82F6'"
                  stroke="#FFFFFF"
                  stroke-width="2"
                />
                <text :x="r.x + 14" :y="r.y + 4" class="map-label">
                  {{ r.name.split('·')[1].trim() }}
                </text>
              </g>
            </svg>
          </div>

          <div class="topo-info tabular">
            <div>
              <span>当前节点</span>
              <strong>{{ currentRegion.name }}</strong>
            </div>
            <div>
              <span>骨干延迟</span>
              <strong class="text-cyan">{{ currentRegion.latency }}</strong>
            </div>
            <div>
              <span>机房 PUE</span>
              <strong>{{ currentRegion.pue }}</strong>
            </div>
            <div>
              <span>主推卡型</span>
              <strong>{{ currentRegion.gpus }}</strong>
            </div>
          </div>
        </div>

        <div class="infra-media">
          <figure class="infra-video">
            <video
              :src="roomLoop"
              :poster="room1"
              autoplay
              muted
              loop
              playsinline
              aria-label="高密机柜实景循环视频"
            />
            <figcaption>
              <div>
                <strong>Tier-3+ 高标准数据中心</strong>
                <span>双路市电冗余 · 智能温控 · 7×24 值守</span>
              </div>
              <span class="live-chip">
                <Activity :size="13" />
                {{ currentRegion.avail }}
              </span>
            </figcaption>
          </figure>

          <div class="infra-thumbs">
            <figure v-for="g in gallery" :key="g.title" class="thumb-card">
              <img :src="g.src" :alt="g.title" loading="lazy" />
              <figcaption>
                <strong>{{ g.title }}</strong>
                <span><MapPin :size="11" /> {{ g.zone }}</span>
              </figcaption>
            </figure>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.network {
  padding: 64px 0;
  background: var(--zs-bg);
}

.wrap {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 28px;
}

.net-head {
  max-width: 40rem;
  margin-bottom: 26px;
}

.net-head h2 {
  margin: 0 0 8px;
  font-family: var(--zs-font-display);
  font-size: clamp(1.5rem, 2.5vw, 2rem);
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.net-head p {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 0.95rem;
}

.net-grid {
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  gap: 20px;
}

.topo-card {
  border-radius: var(--zs-radius-lg);
  background: linear-gradient(155deg, #091326 0%, #102042 100%);
  color: #ffffff;
  padding: 20px 22px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  box-shadow: var(--zs-shadow-elevated);
}

.topo-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.topo-title {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 0.86rem;
  font-weight: 700;
  color: #e2e8f0;
}

.topo-online {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 0.76rem;
  color: #6ee7b7;
  white-space: nowrap;
  flex-shrink: 0;
}

.topo-online i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #10b981;
}

.topo-map-wrap {
  margin: 12px 0;
  border-radius: 12px;
  background: rgba(6, 13, 28, 0.6);
  border: 1px solid rgba(148, 163, 184, 0.14);
  overflow: hidden;
}

.topo-svg {
  width: 100%;
  height: 245px;
  display: block;
}

.map-node {
  cursor: pointer;
}

.map-label {
  fill: #cbd5e1;
  font-size: 11px;
  font-weight: 600;
}

.map-node.is-active .map-label {
  fill: #ffffff;
  font-weight: 700;
}

.topo-info {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  padding-top: 14px;
  border-top: 1px solid rgba(148, 163, 184, 0.16);
}

.topo-info > div {
  display: grid;
  gap: 2px;
}

.topo-info span {
  font-size: 0.72rem;
  color: #94a3b8;
}

.topo-info strong {
  font-size: 0.86rem;
  color: #f8fafc;
}

.text-cyan {
  color: #38bdf8 !important;
}

.infra-media {
  display: grid;
  gap: 14px;
}

.infra-video {
  margin: 0;
  position: relative;
  border-radius: var(--zs-radius-lg);
  overflow: hidden;
  border: 1px solid var(--zs-border);
  background: var(--zs-deep);
  height: 250px;
}

.infra-video video {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.infra-video figcaption {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  padding: 26px 18px 14px;
  background: linear-gradient(180deg, transparent 0%, rgba(9, 19, 38, 0.9) 100%);
  color: #ffffff;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
}

.infra-video strong {
  display: block;
  font-size: 0.95rem;
}

.infra-video span {
  display: block;
  font-size: 0.76rem;
  color: rgba(219, 234, 254, 0.8);
}

.live-chip {
  display: inline-flex !important;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  border-radius: 99px;
  background: rgba(16, 185, 129, 0.2);
  color: #6ee7b7 !important;
  font-size: 0.74rem !important;
  font-weight: 700;
  white-space: nowrap;
}

.infra-thumbs {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.thumb-card {
  margin: 0;
  border-radius: 12px;
  overflow: hidden;
  background: #ffffff;
  border: 1px solid var(--zs-border);
}

.thumb-card img {
  width: 100%;
  height: 92px;
  object-fit: cover;
}

.thumb-card figcaption {
  padding: 10px;
}

.thumb-card strong {
  display: block;
  font-size: 0.8rem;
  color: var(--zs-deep);
}

.thumb-card span {
  margin-top: 3px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 0.72rem;
  color: var(--zs-text-muted);
}

@media (max-width: 960px) {
  .net-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .wrap {
    padding: 0 16px;
  }

  .infra-thumbs {
    grid-template-columns: 1fr;
  }

  .thumb-card {
    display: grid;
    grid-template-columns: 120px 1fr;
    align-items: center;
  }

  .thumb-card img {
    height: 82px;
  }
}
</style>
