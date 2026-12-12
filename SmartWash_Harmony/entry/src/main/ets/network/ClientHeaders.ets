import { connection } from '@kit.NetworkKit'
import { getAppVersionName } from '../utils/AppInfoUtil'

/**
 * 统一客户端归因请求头（ADR-0011，对齐安卓 common:network 的 RequestInterceptor）。
 *
 * 背景：后端 ClientContextFilter 从 X-Platform / X-App-Channel / X-App-Version /
 * X-Network-Type 解析来源归因并写入 MDC，随每条日志输出。鸿蒙端此前未注入这些头，
 * 导致后端日志与登录日志里鸿蒙来源全部落成 unknown，无法与安卓 full/lite、Web 区分。
 *
 * 鸿蒙端无 flavor 变体，故不注入 X-App-Channel（后端缺省 unknown）；
 * 版本号复用 AppInfoUtil.getAppVersionName（包管理器读取，发版自动更新）。
 */

/** 端别标识（后端 ClientContext 合法集：android/ios/harmonyos/web） */
export const CLIENT_PLATFORM: string = 'harmonyos'

/** 网络类型读取失败时的兜底值（后端合法集：wifi/cellular/none/unknown） */
const UNKNOWN: string = 'unknown'

/** 网络类型缓存有效期（毫秒）：网络类型变化不频繁，避免每请求两次异步 binder 调用 */
const NETWORK_CACHE_TTL_MS: number = 60000

let cachedNetworkType: string = UNKNOWN
let networkCachedAt: number = 0

/**
 * 读取当前网络类型（wifi/cellular/none/unknown），对齐安卓 NetworkType.wireName。
 * 结果缓存 60 秒；任何异常一律兜底 unknown，绝不阻断请求（归因是旁路信息）。
 */
export async function getNetworkType(): Promise<string> {
  const now = Date.now()
  if (now - networkCachedAt < NETWORK_CACHE_TTL_MS) {
    return cachedNetworkType
  }
  try {
    const netHandle = await connection.getDefaultNet()
    const capabilities = await connection.getNetCapabilities(netHandle)
    const bearers = capabilities.bearerTypes ?? []
    if (bearers.indexOf(connection.NetBearType.BEARER_WIFI) >= 0) {
      cachedNetworkType = 'wifi'
    } else if (bearers.indexOf(connection.NetBearType.BEARER_CELLULAR) >= 0) {
      cachedNetworkType = 'cellular'
    } else {
      cachedNetworkType = 'none'
    }
  } catch (err) {
    cachedNetworkType = UNKNOWN
  }
  networkCachedAt = now
  return cachedNetworkType
}

/**
 * 组装统一客户端请求头（异步：网络类型需读系统能力）。
 * 供主 instance 请求拦截器与续签裸实例复用，保证所有出网请求归因一致。
 */
export async function buildClientHeaders(): Promise<Record<string, string>> {
  return {
    'X-Platform': CLIENT_PLATFORM,
    'X-App-Version': getAppVersionName(),
    'X-Network-Type': await getNetworkType(),
  }
}
