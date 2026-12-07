import { postAction } from '@/api/manage'

export async function previewPurchaseApplyBudget(params) {
  const res = await postAction('/depotHead/previewPurchaseApplyBudget', params)
  if (!res || res.code !== 200 || !Array.isArray(res.data)) {
    const message = res && res.data && res.data.message
    throw new Error(message || '无法获取预算信息，请重试')
  }
  return res.data
}

export function budgetWarningOptions(h, warnings) {
  return {
    title: '当前部门可用预算不足，是否继续审核？',
    okText: '继续审核',
    cancelText: '取消',
    content: h('ul', warnings.map(item => h('li',
      `${item.organizationName}（${item.year} 年）待发放 ${Number(item.issueAmount).toFixed(2)} 元，可用预算 ${Number(item.availableAmount).toFixed(2)} 元。`
    )))
  }
}
