const path = '/subpackages/community_pkg/agreements/agreements'

export function readAgreement(tab: 'terms' | 'privacy') {
  wx.navigateTo({ url: path + '?tab=' + tab })
}
