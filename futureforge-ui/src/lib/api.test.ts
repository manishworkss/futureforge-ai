import { describe, it, expect, vi, beforeEach } from 'vitest'
import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { api, setAuthTokens } from './api'

describe('api refresh interceptor', () => {
  beforeEach(() => {
    localStorage.clear()
    vi.restoreAllMocks()
  })

  it('performs single-flight refresh on concurrent 401 responses and replays failed requests', async () => {
    setAuthTokens('expired-access-jwt', 'valid-refresh-jwt')

    const adapterSpy = vi.fn(async (config: InternalAxiosRequestConfig) => {
      if (config.headers.Authorization === 'Bearer expired-access-jwt') {
        throw new AxiosError('Unauthorized', 'ERR_BAD_REQUEST', config, undefined, {
          status: 401,
          statusText: 'Unauthorized',
          headers: {},
          config,
          data: { message: 'Expired' },
        })
      }
      return {
        status: 200,
        statusText: 'OK',
        headers: {},
        config,
        data: { success: true, data: { ok: true } },
      }
    })
    api.defaults.adapter = adapterSpy

    const refreshPostSpy = vi.spyOn(axios, 'post').mockResolvedValue({
      data: {
        data: {
          token: 'fresh-access-jwt',
          refreshToken: 'rotated-refresh-jwt',
        },
      },
    })

    const [res1, res2] = await Promise.all([api.get('/api/profile'), api.get('/api/roadmaps')])

    expect(res1.status).toBe(200)
    expect(res2.status).toBe(200)
    expect(refreshPostSpy).toHaveBeenCalledTimes(1)
    expect(localStorage.getItem('accessToken')).toBe('fresh-access-jwt')
    expect(localStorage.getItem('refreshToken')).toBe('rotated-refresh-jwt')
    expect(adapterSpy).toHaveBeenCalledTimes(4)
  })
})
