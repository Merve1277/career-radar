import { afterEach, expect, it, vi } from 'vitest'
import { ExpiredSession } from './identityApi'
import { addTag, InvalidProfile, profileRequest } from './profileApi'

afterEach(() => vi.unstubAllGlobals())

it('normalizes and deduplicates skill and preference chips', () => {
  expect(addTag(['java'], ' ＪAVA ', true)).toEqual(['java'])
  expect(addTag(['iş analisti'], 'İş   Analisti', false)).toEqual(['iş analisti'])
  expect(() => addTag(Array(10).fill('test'), 'new', false)).toThrow(InvalidProfile)
  expect(() => addTag([], 'x'.repeat(81), true)).toThrow(InvalidProfile)
})

it.each([401,403,400])('distinguishes expiration from invalid profile (%i)', async status => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null,{status})))
  await expect(profileRequest(new AbortController().signal)).rejects.toThrow(status === 400 ? InvalidProfile : ExpiredSession)
})
