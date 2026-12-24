<script setup>
import { Play } from 'lucide-vue-next'
import fanEmbed from '../../../assets/hero-fan/fan-embed.webp'
import fanFlux from '../../../assets/hero-fan/fan-flux.webp'
import fanVideoLoop from '../../../assets/hero-fan/fan-video-loop.mp4'
import fanVideoPoster from '../../../assets/hero-fan/fan-video.webp'

defineProps({
  loading: { type: Boolean, default: false },
  modelCount: { type: Number, default: 0 },
})

const FAN_SLOTS = ['back', 'mid', 'front']

function hideBrokenFan(event) {
  if (event?.currentTarget) event.currentTarget.style.display = 'none'
}
</script>

<template>
  <div v-if="loading || modelCount" class="pv-hero__fan" aria-hidden="true">
    <template v-if="loading">
      <span v-for="slot in FAN_SLOTS" :key="slot" class="pv-fancard pv-fancard--skeleton" :class="`pv-fancard--${slot}`"></span>
    </template>
    <template v-else>
      <div class="pv-fancard pv-fancard--back is-cover">
        <img :src="fanEmbed" alt="" draggable="false" @error="hideBrokenFan">
        <span class="pv-fancard__label">Embed · 嵌入</span>
      </div>
      <div class="pv-fancard pv-fancard--mid is-cover">
        <img :src="fanFlux" alt="" draggable="false" @error="hideBrokenFan">
        <span class="pv-fancard__label">Flux · 生图</span>
      </div>
      <div class="pv-fancard pv-fancard--front is-cover">
        <video :src="fanVideoLoop" :poster="fanVideoPoster" autoplay muted loop playsinline @error="hideBrokenFan"></video>
        <span class="pv-fancard__label">
          <span class="pv-fancard__play"><Play :size="11" :stroke-width="0" fill="currentColor" aria-hidden="true" /></span>
          Video · 视频
        </span>
      </div>
    </template>
  </div>
</template>

<style scoped>
.pv-hero__fan {
  position: relative;
  flex: 0 0 425px;
  height: 214px;
  perspective: 900px;
}

.pv-hero__fan::before {
  content: '';
  position: absolute;
  left: 11%;
  right: 5%;
  top: 6%;
  bottom: -6%;
  z-index: -1;
  border-radius: 50%;
  background: radial-gradient(ellipse at center, rgba(255, 255, 255, 0.9), rgba(255, 255, 255, 0) 70%);
  filter: blur(3px);
}

.pv-fancard {
  position: absolute;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border-radius: 18px;
  background: #ddebff;
  box-shadow: 0 24px 45px -16px rgba(13, 50, 112, 0.38), 0 0 0 4px rgba(255, 255, 255, 0.68);
  will-change: transform;
}

.pv-fancard::before {
  content: '';
  position: absolute;
  inset: 0;
  background:
    repeating-linear-gradient(115deg, rgba(255, 255, 255, 0.38) 0 1px, transparent 1px 20px),
    radial-gradient(circle at 70% 26%, rgba(255, 255, 255, 0.9), rgba(255, 255, 255, 0) 58%);
  pointer-events: none;
}

.pv-fancard::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 44%;
  background: linear-gradient(180deg, rgba(7, 26, 54, 0), rgba(7, 26, 54, 0.62));
  pointer-events: none;
}

.pv-fancard.is-cover {
  background: linear-gradient(145deg, #dcebff, #eef7ff 55%, #bbd9ff);
}

.pv-fancard.is-cover::before {
  display: none;
}

.pv-fancard img,
.pv-fancard video {
  position: absolute;
  inset: 0;
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.pv-fancard__play {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.92);
  color: #1358ce;
}

.pv-fancard.is-text {
  background: linear-gradient(145deg, #edf5ff 0%, #c5deff 58%, #dcebff 100%);
}

.pv-fancard.is-image {
  background: linear-gradient(145deg, #e4f0ff 0%, #b7d4ff 58%, #d6e8ff 100%);
}

.pv-fancard.is-video {
  background: linear-gradient(145deg, #e7f2ff 0%, #bedbff 58%, #d7e9ff 100%);
}

.pv-fancard.is-embedding {
  background: linear-gradient(145deg, #eaf4ff 0%, #c5deff 58%, #e2efff 100%);
}

.pv-fancard.is-audio {
  background: linear-gradient(145deg, #edf6ff 0%, #c7e1ff 58%, #e0eeff 100%);
}

.pv-fancard__art {
  position: relative;
  z-index: 1;
  display: grid;
  place-items: center;
}

.pv-fancard__label {
  position: absolute;
  right: 10px;
  bottom: 9px;
  left: 11px;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  overflow: hidden;
  color: #ffffff;
  font-size: 12px;
  font-weight: 600;
  text-shadow: 0 1px 8px rgba(0, 20, 60, 0.55);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv-fancard--back {
  top: 18px;
  left: 34px;
  z-index: 1;
  width: 148px;
  height: 182px;
  transform: rotate(-11deg);
  animation: pvFloatA 9s ease-in-out infinite alternate;
}

.pv-fancard--mid {
  top: 8px;
  left: 114px;
  z-index: 2;
  width: 154px;
  height: 190px;
  transform: rotate(-2deg);
  animation: pvFloatB 7.5s ease-in-out infinite alternate;
}

.pv-fancard--front {
  top: 16px;
  left: 202px;
  z-index: 3;
  width: 168px;
  height: 204px;
  transform: rotate(8deg);
  animation: pvFloatC 8.5s ease-in-out infinite alternate;
}

.pv-fancard--back .pv-fancard__label,
.pv-fancard--mid .pv-fancard__label {
  display: none;
}

.pv-fancard--back :deep(.mlogo--fan) {
  width: 86px;
  height: 86px;
  border-radius: 16px;
}

.pv-fancard--back :deep(.mlogo--fan .mlogo__mono) {
  font-size: 34px;
}

.pv-fancard--mid :deep(.mlogo--fan) {
  width: 92px;
  height: 92px;
  border-radius: 17px;
}

.pv-fancard--mid :deep(.mlogo--fan .mlogo__mono) {
  font-size: 36px;
}

.pv-fancard--front :deep(.mlogo--fan) {
  width: 104px;
  height: 104px;
  border-radius: 20px;
}

.pv-fancard--skeleton {
  background: linear-gradient(145deg, #eff5fc, #e3edf8);
}

.pv-fancard--skeleton::before {
  opacity: 0.35;
}

.pv-fancard--skeleton::after {
  display: none;
}

@keyframes pvFloatA {
  0% { transform: translateY(0) rotate(-11deg); }
  100% { transform: translateY(-7px) rotate(-9.5deg); }
}

@keyframes pvFloatB {
  0% { transform: translateY(0) rotate(-2deg); }
  100% { transform: translateY(-5px) rotate(-0.5deg); }
}

@keyframes pvFloatC {
  0% { transform: translateY(0) rotate(8deg); }
  100% { transform: translateY(-8px) rotate(6.5deg); }
}

@media (max-width: 1080px) {
  .pv-hero__fan {
        flex-basis: 360px;
        height: 202px;
        margin-left: -18px;
        transform: scale(0.86);
        transform-origin: right center;
      }
}

@media (max-width: 820px) {
  .pv-hero__fan {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        flex: none;
        gap: 10px;
        width: 100%;
        height: 124px;
        margin: 0;
        transform: none;
        perspective: none;
      }

  .pv-hero__fan::before {
        display: none;
      }

  .pv-fancard {
        position: relative;
        inset: auto !important;
        width: auto !important;
        height: 120px !important;
        border-radius: 14px;
        box-shadow: 0 12px 24px -14px rgba(13, 50, 112, 0.35), 0 0 0 3px rgba(255, 255, 255, 0.65);
        animation: none !important;
        transform: none !important;
      }

  .pv-fancard::after {
        height: 50%;
      }

  .pv-fancard__label {
        right: 8px;
        bottom: 6px;
        left: 8px;
        display: flex !important;
        font-size: 11.5px;
      }

  .pv-fancard__play {
        display: none;
      }

  .pv-fancard :deep(.mlogo--fan) {
        width: 54px;
        height: 54px;
        border-radius: 11px;
      }

  .pv-fancard :deep(.mlogo--fan .mlogo__mono) {
        font-size: 22px;
      }

  .pv-fancard :deep(.mlogo--fan .mlogo__cat) {
        right: 10%;
        bottom: 10%;
        width: 10px;
        height: 10px;
      }
}

@media (max-width: 420px) {
  .pv-hero__fan {
        height: 108px;
        gap: 8px;
      }

  .pv-fancard {
        height: 104px !important;
        border-radius: 12px;
      }

  .pv-fancard :deep(.mlogo--fan) {
        width: 44px;
        height: 44px;
        border-radius: 10px;
      }

  .pv-fancard :deep(.mlogo--fan .mlogo__mono) {
        font-size: 19px;
      }
}

@media (prefers-reduced-motion: reduce) {
  .pv-fancard {
        animation: none !important;
      }
}
</style>
