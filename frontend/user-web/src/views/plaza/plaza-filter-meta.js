import {
  ArrowDown,
  ArrowUp,
  Building2,
  Clock,
  Compass,
  Layers,
  SlidersHorizontal,
  Tag,
} from 'lucide-vue-next'

export const FILTER_GROUPS = {
  series: { label: '系列', icon: Layers },
  inputModality: { label: '输入模态', icon: ArrowDown },
  ctxMin: { label: '上下文长度', icon: Clock },
  priceInMax: { label: '提示词定价', icon: Tag },
  outputModality: { label: '输出模态', icon: ArrowUp },
  scene: { label: '应用场景', icon: Compass },
  supportParam: { label: '支持参数', icon: SlidersHorizontal },
  providerId: { label: '厂商', icon: Building2 },
}

export const PRIMARY_FILTERS = ['series', 'inputModality', 'ctxMin', 'priceInMax']
export const SECONDARY_FILTERS = ['outputModality', 'scene', 'supportParam', 'providerId']
export const ALL_FILTERS = [...PRIMARY_FILTERS, ...SECONDARY_FILTERS]

export const FALLBACK_CTX_BUCKETS = [
  { id: '8k', label: '≥8K', min: 8000 },
  { id: '32k', label: '≥32K', min: 32000 },
  { id: '128k', label: '≥128K', min: 128000 },
  { id: '200k', label: '≥200K', min: 200000 },
]

export const FALLBACK_PRICE_BUCKETS = [
  { id: 'lt1', label: '输入 < ¥1/M', maxCents: 100 },
  { id: 'lt2', label: '输入 < ¥2/M', maxCents: 200 },
  { id: 'lt5', label: '输入 < ¥5/M', maxCents: 500 },
]

export const SORT_OPTIONS = [
  { value: 'default', label: '推荐排序' },
  { value: 'priceIn', label: '输入价从低到高' },
  { value: 'priceOut', label: '输出价从低到高' },
  { value: 'save', label: '优惠幅度优先' },
  { value: 'ctx', label: '上下文从大到小' },
]
