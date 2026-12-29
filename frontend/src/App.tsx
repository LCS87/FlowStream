import { FormEvent, useEffect, useState } from 'react'
import { Link, NavLink, Navigate, Route, Routes, useNavigate } from 'react-router-dom'
import { api } from './api/client'
import { clearToken, getSession, hasRole, setToken } from './auth'

type Page<T> = { content: T[] }

function useSessionState() {
  const [session, setSession] = useState(getSession())
  return { session, refresh: () => setSession(getSession()) }
}

function Layout({ children }: { children: any }) {
  const { session, refresh } = useSessionState()
  const nav = useNavigate()
  if (!session) return <Navigate to="/login" replace />
  return (
    <div className="layout">
      <aside>
        <h1>FlowStream</h1>
        <div className="muted">org: {session.organizationId || '-'}<br/>user: {session.subject || '-'}<br/>roles: {session.roles.join(', ') || '-'}</div>
        <nav>
          <NavLink to="/">Dashboard</NavLink>
          <NavLink to="/integrations">Integrações</NavLink>
          <NavLink to="/batches">Lotes</NavLink>
          <NavLink to="/dlq">DLQ / Inconsistências</NavLink>
          <NavLink to="/notifications">Notificações</NavLink>
        </nav>
        <div style={{marginTop:20}}>
          <button className="secondary" onClick={() => { clearToken(); refresh(); nav('/login') }}>Sair</button>
        </div>
      </aside>
      <main>{children}</main>
    </div>
  )
}

function Login() {
  const nav = useNavigate()
  const [token, setTokenValue] = useState('')
  const [error, setError] = useState('')
  function submit(e: FormEvent) {
    e.preventDefault()
    if (!token.trim()) { setError('Informe um JWT.'); return }
    try {
      const part = token.split('.')[1]
      if (!part) throw new Error('invalid')
      JSON.parse(atob(part.replace(/-/g,'+').replace(/_/g,'/')))
      setToken(token)
      nav('/')
    } catch { setError('Token inválido (JWT malformado).') }
  }
  return (
    <div className="login">
      <div className="card">
        <h2>Entrar no FlowStream</h2>
        <p>Cole um JWT de acesso (OAuth2 Resource Server). O token deve conter as claims <code>sub</code>, <code>organization_id</code> e <code>roles</code>.</p>
        <form onSubmit={submit}>
          <label>JWT
            <textarea rows={6} value={token} onChange={e => setTokenValue(e.target.value)} placeholder="eyJ..." />
          </label>
          {error && <div className="error">{error}</div>}
          <button type="submit">Entrar</button>
        </form>
      </div>
    </div>
  )
}

function Dashboard() {
  const [data, setData] = useState<any>(null)
  const [err, setErr] = useState('')
  useEffect(() => { api<any>('/api/v1/dashboards/overview').then(setData).catch(e => setErr(String(e))) }, [])
  return (
    <Layout>
      <div className="topbar"><h2>Dashboard</h2><span className="badge">visão geral</span></div>
      {err && <div className="card error">Falha ao carregar: {err}</div>}
      <div className="grid">
        <div className="kpi"><div className="label">Fontes</div><div className="value">{data?.sources ?? '-'}</div></div>
        <div className="kpi"><div className="label">Integrações</div><div className="value">{data?.integrations ?? '-'}</div></div>
        <div className="kpi"><div className="label">Ativas</div><div className="value">{data?.activeIntegrations ?? '-'}</div></div>
        <div className="kpi"><div className="label">Degradadas</div><div className="value">{data?.degradedIntegrations ?? '-'}</div></div>
      </div>
      <div className="card" style={{marginTop:16}}>
        <h3>Estado do painel</h3>
        <p>Este painel consome os serviços do FlowStream via Gateway (<code>VITE_API_BASE_URL</code>). Use as telas ao lado para gerenciar integrações, importar lotes, inspecionar DLQ/inconsistências e ver notificações.</p>
      </div>
    </Layout>
  )
}

function Integrations() {
  const session = getSession()
  const canManage = hasRole(session, 'ADMIN', 'INTEGRATION_MANAGER')
  const [sources, setSources] = useState<any[]>([])
  const [integrations, setIntegrations] = useState<any[]>([])
  const [msg, setMsg] = useState('')
  const [err, setErr] = useState('')
  const [form, setForm] = useState({ name: '', type: 'REST', description: '' })
  const [iform, setIform] = useState({ name: '', sourceId: '', endpointUrl: '' })

  async function load() {
    try {
      const [s, i] = await Promise.all([api<Page<any>>('/api/v1/sources?size=50'), api<Page<any>>('/api/v1/integrations?size=50')])
      setSources(s.content || []); setIntegrations(i.content || [])
    } catch (e:any) { setErr(String(e.message || e)) }
  }
  useEffect(() => { load() }, [])

  async function createSource(e: FormEvent) {
    e.preventDefault(); setMsg(''); setErr('')
    try { await api('/api/v1/sources', { method: 'POST', body: JSON.stringify(form) }); setMsg('Fonte criada.'); setForm({name:'',type:'REST',description:''}); load() }
    catch (e:any) { setErr(String(e.message || e)) }
  }
  async function createIntegration(e: FormEvent) {
    e.preventDefault(); setMsg(''); setErr('')
    try { await api('/api/v1/integrations', { method: 'POST', body: JSON.stringify(iform) }); setMsg('Integração criada.'); setIform({name:'',sourceId:'',endpointUrl:''}); load() }
    catch (e:any) { setErr(String(e.message || e)) }
  }

  return (
    <Layout>
      <div className="topbar"><h2>Integrações</h2></div>
      {msg && <div className="card ok">{msg}</div>}
      {err && <div className="card error">{err}</div>}
      <div className="grid">
        <div className="card">
          <h3>Nova fonte</h3>
          {!canManage && <p className="muted">Requer papel ADMIN ou INTEGRATION_MANAGER.</p>}
          <form onSubmit={createSource}>
            <label>Nome<input value={form.name} onChange={e=>setForm({...form,name:e.target.value})} required /></label>
            <label>Tipo<select value={form.type} onChange={e=>setForm({...form,type:e.target.value})}><option>REST</option><option>API</option><option>CSV</option><option>JSON</option></select></label>
            <label>Descrição<input value={form.description} onChange={e=>setForm({...form,description:e.target.value})} /></label>
            <button disabled={!canManage}>Criar fonte</button>
          </form>
        </div>
        <div className="card">
          <h3>Nova integração</h3>
          <form onSubmit={createIntegration}>
            <label>Nome<input value={iform.name} onChange={e=>setIform({...iform,name:e.target.value})} required /></label>
            <label>Source ID<input value={iform.sourceId} onChange={e=>setIform({...iform,sourceId:e.target.value})} required placeholder="id da fonte" /></label>
            <label>Endpoint URL<input value={iform.endpointUrl} onChange={e=>setIform({...iform,endpointUrl:e.target.value})} /></label>
            <button disabled={!canManage}>Criar integração</button>
          </form>
        </div>
      </div>
      <div className="card">
        <h3>Fontes cadastradas</h3>
        <table><thead><tr><th>ID</th><th>Nome</th><th>Tipo</th></tr></thead>
          <tbody>{sources.map(s => <tr key={s.id}><td>{s.id}</td><td>{s.name}</td><td>{s.type}</td></tr>)}</tbody></table>
      </div>
      <div className="card">
        <h3>Integrações cadastradas</h3>
        <table><thead><tr><th>ID</th><th>Nome</th><th>Source</th><th>Status</th></tr></thead>
          <tbody>{integrations.map(i => <tr key={i.id}><td>{i.id}</td><td>{i.name}</td><td>{i.sourceId}</td><td><span className="badge">{i.status}</span></td></tr>)}</tbody></table>
      </div>
    </Layout>
  )
}

function Batches() {
  const session = getSession()
  const canRun = hasRole(session, 'ADMIN', 'INTEGRATION_MANAGER', 'OPERATOR')
  const [fileName, setFileName] = useState('lote.csv')
  const [content, setContent] = useState('externalId,amount,currency\n1,10.0,BRL\n2,20.0,BRL')
  const [result, setResult] = useState<any>(null)
  const [err, setErr] = useState('')
  async function submit(e: FormEvent) {
    e.preventDefault(); setErr('')
    try { setResult(await api('/api/v1/batches', { method:'POST', body: JSON.stringify({fileName, content}) })) }
    catch (e:any) { setErr(String(e.message || e)) }
  }
  return (
    <Layout>
      <div className="topbar"><h2>Lotes (CSV/JSON)</h2></div>
      {err && <div className="card error">{err}</div>}
      <div className="card">
        <form onSubmit={submit}>
          <label>Nome do arquivo<input value={fileName} onChange={e=>setFileName(e.target.value)} /></label>
          <label>Conteúdo<textarea rows={8} value={content} onChange={e=>setContent(e.target.value)} /></label>
          <button disabled={!canRun}>Enviar lote</button>
        </form>
      </div>
      {result && <div className="card"><h3>Resultado</h3><pre>{JSON.stringify(result, null, 2)}</pre></div>}
    </Layout>
  )
}

function DlqPage() {
  const session = getSession()
  const canReplay = hasRole(session, 'ADMIN', 'OPERATOR')
  const [items, setItems] = useState<any[]>([])
  const [incs, setIncs] = useState<any[]>([])
  const [msg, setMsg] = useState('')
  const [err, setErr] = useState('')
  async function load() {
    setErr('')
    try {
      const [d, i] = await Promise.all([api<Page<any>>('/api/v1/dlq?size=50'), api<Page<any>>('/api/v1/inconsistencies?size=50')])
      setItems(d.content || []); setIncs(i.content || [])
    } catch (e:any) { setErr(String(e.message || e)) }
  }
  useEffect(() => { load() }, [])
  async function replay(id: string) {
    setMsg(''); setErr('')
    try { await api(`/api/v1/dlq/${id}/replay`, { method: 'POST' }); setMsg(`Replay solicitado para ${id}`); load() }
    catch (e:any) { setErr(String(e.message || e)) }
  }
  return (
    <Layout>
      <div className="topbar"><h2>DLQ / Inconsistências</h2><button className="secondary" onClick={load}>Atualizar</button></div>
      {msg && <div className="card ok">{msg}</div>}
      {err && <div className="card error">{err}</div>}
      <div className="card">
        <h3>Dead Letter Queue</h3>
        <table><thead><tr><th>ID</th><th>Evento</th><th>Motivo</th><th>Status</th><th></th></tr></thead>
          <tbody>{items.map(i => <tr key={i.id}><td>{i.id}</td><td>{i.eventId}</td><td>{i.reason}</td><td>{i.status}</td><td>{canReplay && <button onClick={()=>replay(i.id)}>Reprocessar</button>}</td></tr>)}</tbody></table>
      </div>
      <div className="card">
        <h3>Inconsistências</h3>
        <table><thead><tr><th>Evento</th><th>Código</th><th>Detalhe</th></tr></thead>
          <tbody>{incs.map(i => <tr key={i.id}><td>{i.eventId}</td><td>{i.code}</td><td>{i.detail}</td></tr>)}</tbody></table>
      </div>
    </Layout>
  )
}

function Notifications() {
  const [items, setItems] = useState<any[]>([])
  const [err, setErr] = useState('')
  useEffect(() => { api<Page<any>>('/api/v1/notifications?size=50').then(r => setItems(r.content || [])).catch(e => setErr(String(e))) }, [])
  return (
    <Layout>
      <div className="topbar"><h2>Notificações</h2></div>
      {err && <div className="card error">{err}</div>}
      <div className="card">
        <table><thead><tr><th>Quando</th><th>Tipo</th><th>Título</th><th>Status</th><th>Mensagem</th></tr></thead>
          <tbody>{items.map(n => <tr key={n.id}><td>{n.createdAt}</td><td>{n.type}</td><td>{n.title}</td><td>{n.status}</td><td>{n.message}</td></tr>)}</tbody></table>
      </div>
    </Layout>
  )
}

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/" element={<Dashboard />} />
      <Route path="/integrations" element={<Integrations />} />
      <Route path="/batches" element={<Batches />} />
      <Route path="/dlq" element={<DlqPage />} />
      <Route path="/notifications" element={<Notifications />} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
