import glm from '../../assets/model-covers/glm.webp'
import kimi from '../../assets/model-covers/kimi.webp'
import flux from '../../assets/model-covers/flux.webp'
import mock from '../../assets/model-covers/mock.webp'
import embed from '../../assets/model-covers/embed.webp'
import video from '../../assets/model-covers/video.webp'

/**
 * 系列封面图：只做卡片/详情背景，不替代模型 logoUrl；未知 series 返回空串由调用方用中性底。
 */
// 目录里视频系列存为 "Kling"，与 video 共用同一张封面。
const COVER_BY_SERIES = { glm, kimi, flux, mock, embed, video, kling: video }

export function coverForSeries(series) {
  const key = String(series || '').trim().toLowerCase()
  return COVER_BY_SERIES[key] || ''
}

export function modelCover(model) {
  return coverForSeries(model?.series)
}
