import { expect,it,vi,afterEach } from 'vitest'
import { renderToStaticMarkup } from 'react-dom/server'
import { MatchRow, type Match } from './Matches'
import { setPreference } from './monitoringApi'

afterEach(()=>vi.unstubAllGlobals())
const fixture:Match={id:'fixture',source:'DEMO',company:'Fixture',title:'Developer',city:null,
  matching:['Java'],missing:['Docker'],preferences:[],differences:[],satisfied:[],failed:[],
  verify:['Deneyimi kontrol et'],relevant:false}

it('labels examples and keeps uncertain outcomes, without a percentage',()=>{
  const html=renderToStaticMarkup(<MatchRow item={fixture} first/>)
  for(const label of ['Demo','İncelemeye açık','Java','Docker','Deneyimi kontrol et','/applications?record=fixture'])
    expect(html).toContain(label)
  expect(html).not.toContain('%')
  expect(html).not.toContain('/jobs/')
})

it('distinguishes a known mismatch and links real jobs only to the catalog',()=>{
  const html=renderToStaticMarkup(<MatchRow item={{...fixture,source:'JOBICY',failed:['KPSS']}} first={false}/>)
  expect(html).toContain('/jobs/fixture')
  expect(html).toContain('Karşılanmayan şartlar')
  expect(html).not.toContain('Demo')
})

it('opts into relevant-only notifications without sending any profile data',async()=>{
  const fetch=vi.fn().mockResolvedValue(new Response(null,{status:204}))
  vi.stubGlobal('fetch',fetch)
  await setPreference(true,crypto.randomUUID(),true)
  expect(JSON.parse(fetch.mock.calls[0][1].body)).toEqual({enabled:true,relevantOnly:true})
})
