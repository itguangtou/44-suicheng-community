import { resolveMediaUrl } from './media'
// 分类来自服务接口。标题、价格、时长以实际项目为准。
export const elderCards = [
  { category: '助餐', name: '助餐服务', cover: resolveMediaUrl('/api/uploads/care/care_meal.jpg'), recommendation: resolveMediaUrl('/api/uploads/care/recommend_meal.jpg'), desc: '营养餐送到家，可备注口味和忌口。', price: 1500, minutes: 30 },
  { category: '助洁', name: '助洁服务', cover: resolveMediaUrl('/api/uploads/care/care_clean.jpg'), recommendation: resolveMediaUrl('/api/uploads/care/recommend_clean.jpg'), desc: '清扫地面、整理居室，清洁厨房和卫生间。', price: 8800, minutes: 120 },
  { category: '助浴', name: '助浴服务', cover: resolveMediaUrl('/api/uploads/care/care_bath.jpg'), recommendation: resolveMediaUrl('/api/uploads/care/recommend_bath.jpg'), desc: '协助擦浴、更衣和保暖，全程看护。', price: 12800, minutes: 60 },
  { category: '助医', name: '助医服务', cover: resolveMediaUrl('/api/uploads/care/care_medical.jpg'), recommendation: resolveMediaUrl('/api/uploads/care/recommend_medical.jpg'), desc: '陪同就诊，协助挂号、取药和往返。', price: 18000, minutes: 240 },
  { category: '健康监测', name: '健康监测', cover: resolveMediaUrl('/api/uploads/care/care_health.jpg'), desc: '上门测量血压、血糖、心率、血氧和体温。', price: 0, minutes: 20 },
  { category: '助行代办', name: '助行与代办', cover: resolveMediaUrl('/api/uploads/care/care_walk.jpg'), desc: '陪同散步、外出办事，协助日常代办。', price: 4000, minutes: 60 },
  { category: '助急慰藉', name: '助急与精神慰藉', cover: resolveMediaUrl('/api/uploads/care/care_comfort.jpg'), desc: '定期探访、电话问候与陪伴，非紧急救援。', price: 0, minutes: 30 },
]

export function serviceCover(category: string): string {
  const card = elderCards.find(c => c.category === category)
  return card?.cover || '/assets/icons/quick_service.png'
}
