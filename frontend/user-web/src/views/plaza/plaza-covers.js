import glm from '../../assets/model-covers/glm.webp'
import kimi from '../../assets/model-covers/kimi.webp'
import flux from '../../assets/model-covers/flux.webp'
import mock from '../../assets/model-covers/mock.webp'
import embed from '../../assets/model-covers/embed.webp'
import video from '../../assets/model-covers/video.webp'

/**
 * B2 series atmosphere art. These images are decorative card/detail backgrounds only —
 * they never replace the model's own logoUrl and unknown series get a neutral fallback.
 */
// The catalog stores the video series as "Kling" (the Video family), so it
// shares the Video atmosphere art. Unknown/empty series use the neutral fallback.
const COVER_BY_SERIES = { glm, kimi, flux, mock, embed, video, kling: video }

export function coverForSeries(series) {
  const key = String(series || '').trim().toLowerCase()
  return COVER_BY_SERIES[key] || ''
}

export function modelCover(model) {
  return coverForSeries(model?.series)
}
