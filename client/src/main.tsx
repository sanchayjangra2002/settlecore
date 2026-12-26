import React,{useEffect,useState} from 'react'; import {createRoot} from 'react-dom/client'; import './styles.css';
const inr=(p:number)=>'₹'+(p/100).toLocaleString('en-IN',{minimumFractionDigits:2});
const api=async(path:string,opts:any={})=>{
  const token=localStorage.getItem('sc_token');
  const r=await fetch(path,{...opts,headers:{'content-type':'application/json',...(token?{authorization:`Bearer ${token}`}:{}),...(opts.headers||{})}});
  const data=await r.json().catch(()=>({}));
  if(!r.ok) throw new Error(data?.error?.message||`Request failed (${r.status})`);
  return data;
};
const Badge=({s}:{s:string})=><span className={`badge b-${s}`}>{s.replace(/_/g,' ')}</span>;
function App(){
  const [user,setUser]=useState<any>(()=>{try{return JSON.parse(localStorage.getItem('sc_user')||'null')}catch{return null}});
  const [view,setView]=useState('overview'); const [msg,setMsg]=useState(''); const [err,setErr]=useState('');
  const flash=(m:string)=>{setMsg(m);setErr('');setTimeout(()=>setMsg(''),4000)};
  const fail=(e:any)=>setErr(e.message);
  if(!user) return <Auth onLogin={(u:any)=>setUser(u)}/>;
  return <div className="shell">
    <aside><div className="logo">◆ SettleCore</div><div className="sub">Payments & Reconciliation</div>
      {['overview','payments','reconciliation','webhooks','audit'].map(v=><button key={v} className={view===v?'nav active':'nav'} onClick={()=>setView(v)}>{v==='audit'?'Audit log':v[0].toUpperCase()+v.slice(1)}</button>)}
      <div className="sidefoot"><div>{user.name}</div><div className="muted">{user.email} · {user.role}</div>
      <button className="link" onClick={()=>{localStorage.clear();setUser(null)}}>Log out</button></div></aside>
    <main>{msg&&<div className="toast ok">{msg}</div>}{err&&<div className="toast bad">{err}<button className="link" onClick={()=>setErr('')}>×</button></div>}
      {view==='overview'&&<Overview go={setView}/>}
      {view==='payments'&&<Payments flash={flash} fail={fail}/>}
      {view==='reconciliation'&&<Recon flash={flash} fail={fail}/>}
      {view==='webhooks'&&<Webhooks flash={flash} fail={fail}/>}
      {view==='audit'&&<Audit/>}
    </main></div>;
}
function Auth({onLogin}:{onLogin:any}){
  const [email,setEmail]=useState('demo@settlecore.dev'); const [password,setPassword]=useState('Demo@12345');
  const [name,setName]=useState(''); const [mode,setMode]=useState('login'); const [err,setErr]=useState('');
  const submit=async(e:any)=>{e.preventDefault();try{
    const d=await api(mode==='login'?'/api/auth/login':'/api/auth/register',{method:'POST',body:JSON.stringify(mode==='login'?{email,password}:{name,email,password})});
    localStorage.setItem('sc_token',d.token); localStorage.setItem('sc_user',JSON.stringify(d.merchant)); onLogin(d.merchant);
  }catch(x:any){setErr(x.message)}};
  return <div className="auth"><form className="card authcard" onSubmit={submit}>
    <div className="logo dark">◆ SettleCore</div><h1>{mode==='login'?'Merchant sign in':'Create merchant account'}</h1>
    <p className="muted">Payment processing, double-entry ledger, webhooks and settlement reconciliation — simulated gateway, no real money.</p>
    {err&&<div className="toast bad">{err}</div>}
    {mode==='register'&&<label>Business name<input value={name} onChange={e=>setName(e.target.value)} required/></label>}
    <label>Email<input value={email} onChange={e=>setEmail(e.target.value)} required/></label>
    <label>Password<input type="password" value={password} onChange={e=>setPassword(e.target.value)} required/></label>
    <button className="primary wide">{mode==='login'?'Sign in':'Register'}</button>
    <p className="muted center">Demo: demo@settlecore.dev / Demo@12345 · Viewer: viewer@settlecore.dev</p>
    <button type="button" className="link center" onClick={()=>setMode(mode==='login'?'register':'login')}>{mode==='login'?'New merchant? Register':'Already registered? Sign in'}</button>
  </form></div>;
}
function Overview({go}:{go:any}){
  const [d,setD]=useState<any>(null); const [pays,setPays]=useState<any[]>([]);
  useEffect(()=>{api('/api/overview').then(setD);api('/api/payments').then(r=>setPays(r.payments.slice(0,6)))},[]);
  if(!d) return <p>Loading…</p>;
  return <><h1>Overview</h1><p className="muted">Live view of your simulated gateway activity. Balance is derived from the double-entry ledger, never stored as a mutable number.</p>
  <div className="grid4">
    <div className="card stat"><span>Merchant balance</span><strong>{inr(d.balance_paise)}</strong><small>from ledger entries</small></div>
    <div className="card stat"><span>Gross volume</span><strong>{inr(d.volume_paise)}</strong><small>successful payments</small></div>
    <div className="card stat"><span>Success rate</span><strong>{d.success_rate}%</strong><small>of attempted checkouts</small></div>
    <div className="card stat"><span>Total payments</span><strong>{d.total_payments}</strong><small>all statuses</small></div>
  </div>
  <div className="card"><div className="rowhead"><h2>Recent payments</h2><button className="primary" onClick={()=>go('payments')}>Create payment</button></div>
  <PaymentTable pays={pays}/></div></>;
}
function PaymentTable({pays,onSelect}:{pays:any[],onSelect?:any}){
  return <table><thead><tr><th>Reference</th><th>Description</th><th>Amount</th><th>Fee</th><th>Status</th><th>Created</th></tr></thead>
  <tbody>{pays.map(p=><tr key={p.id} onClick={()=>onSelect&&onSelect(p.id)} className={onSelect?'clickable':''}>
    <td className="mono">{p.reference}</td><td>{p.description||'—'}</td><td>{inr(p.amount_paise)}</td><td>{inr(p.fee_paise)}</td><td><Badge s={p.status}/></td><td>{new Date(p.created_at).toLocaleDateString('en-IN')}</td></tr>)}
    {pays.length===0&&<tr><td colSpan={6} className="muted">No payments yet.</td></tr>}</tbody></table>;
}
function Payments({flash,fail}:{flash:any,fail:any}){
  const [pays,setPays]=useState<any[]>([]); const [filter,setFilter]=useState(''); const [sel,setSel]=useState<any>(null);
  const [amount,setAmount]=useState('1499'); const [desc,setDesc]=useState('Order — '); const [email,setEmail]=useState('customer@example.com');
  const [refundAmt,setRefundAmt]=useState('');
  const load=()=>api('/api/payments'+(filter?`?status=${filter}`:'')).then(r=>setPays(r.payments)).catch(fail);
  useEffect(()=>{load()},[filter]);
  const open=async(id:string)=>{try{setSel(await api(`/api/payments/${id}`))}catch(e){fail(e)}};
  const create=async(e:any)=>{e.preventDefault();try{
    const key='ui-'+Date.now();
    const d=await api('/api/payments',{method:'POST',headers:{'idempotency-key':key},body:JSON.stringify({amount_paise:Math.round(parseFloat(amount)*100),description:desc,customer_email:email})});
    flash(`Payment link created: ${d.payment.reference} (Idempotency-Key ${key})`); load(); open(d.payment.id);
  }catch(x){fail(x)}};
  const checkout=async(outcome:string)=>{try{await api(`/api/payments/${sel.payment.id}/checkout`,{method:'POST',body:JSON.stringify({outcome})});flash(`Checkout ${outcome==='success'?'succeeded':'failed'} — ledger & webhooks updated.`);load();open(sel.payment.id)}catch(x){fail(x)}};
  const refund=async()=>{try{await api(`/api/payments/${sel.payment.id}/refunds`,{method:'POST',body:JSON.stringify({amount_paise:Math.round(parseFloat(refundAmt)*100),reason:'Requested from dashboard'})});flash('Refund processed and recorded in the ledger.');setRefundAmt('');load();open(sel.payment.id)}catch(x){fail(x)}};
  return <><h1>Payments</h1>
  <div className="card"><h2>Create payment link</h2><form className="inlineform" onSubmit={create}>
    <label>Amount (₹)<input type="number" step="0.01" min="1" value={amount} onChange={e=>setAmount(e.target.value)} required/></label>
    <label>Description<input value={desc} onChange={e=>setDesc(e.target.value)}/></label>
    <label>Customer email<input value={email} onChange={e=>setEmail(e.target.value)}/></label>
    <button className="primary">Create payment</button></form>
    <p className="muted">Amounts are stored as integer paise. Creation sends an Idempotency-Key, so a retried request can never create a duplicate payment.</p></div>
  <div className="card"><div className="rowhead"><h2>All payments</h2>
    <select value={filter} onChange={e=>setFilter(e.target.value)}><option value="">All statuses</option>
    {['created','pending','succeeded','failed','partially_refunded','refunded'].map(s=><option key={s} value={s}>{s.replace(/_/g,' ')}</option>)}</select></div>
    <PaymentTable pays={pays} onSelect={open}/></div>
  {sel&&<div className="card"><h2>{sel.payment.reference} <Badge s={sel.payment.status}/></h2>
    <p>{sel.payment.description} · {inr(sel.payment.amount_paise)} · fee {inr(sel.payment.fee_paise)} · refunded {inr(sel.payment.refunded_paise)} · {sel.payment.customer_email}</p>
    {sel.payment.status==='created'&&<div className="actions"><span>Simulated checkout:</span>
      <button className="primary" onClick={()=>checkout('success')}>Pay — success</button>
      <button className="danger" onClick={()=>checkout('failure')}>Pay — failure</button></div>}
    {['succeeded','partially_refunded'].includes(sel.payment.status)&&<div className="actions">
      <input type="number" step="0.01" placeholder="Refund amount ₹" value={refundAmt} onChange={e=>setRefundAmt(e.target.value)}/>
      <button className="primary" onClick={refund}>Issue refund</button>
      <span className="muted">Max {inr(sel.payment.amount_paise-sel.payment.refunded_paise)}</span></div>}
    <h3>Ledger entries (double-entry)</h3>
    {sel.ledger_entries.length?<table><thead><tr><th>Account</th><th>Debit</th><th>Credit</th><th>Memo</th></tr></thead><tbody>
      {sel.ledger_entries.map((l:any)=><tr key={l.id}><td className="mono">{l.account}</td><td>{l.debit_paise?inr(l.debit_paise):'—'}</td><td>{l.credit_paise?inr(l.credit_paise):'—'}</td><td>{l.memo}</td></tr>)}</tbody></table>
      :<p className="muted">No ledger entries yet — money only moves on successful payment/refund.</p>}
    <h3>Timeline</h3><ul className="timeline">{sel.timeline.map((t:any)=><li key={t.id}><strong>{t.action}</strong> · {new Date(t.created_at).toLocaleString('en-IN')} · {t.actor}</li>)}</ul>
  </div>}</>;
}
const SAMPLE_CSV=`reference,amount_paise
demo_order_1042,499900
demo_order_1043,129900
demo_order_1044,2499000
demo_order_1048,349900
demo_order_9999,77700`;
function Recon({flash,fail}:{flash:any,fail:any}){
  const [csv,setCsv]=useState(SAMPLE_CSV); const [r,setR]=useState<any>(null);
  const run=async()=>{try{const d=await api('/api/reconciliation',{method:'POST',body:JSON.stringify({csv})});setR(d);flash('Reconciliation complete.')}catch(x){fail(x)}};
  const Section=({title,items,render}:{title:string,items:any[],render:any})=><div className="card"><h3>{title} ({items.length})</h3>
    {items.length?<ul>{items.map((i:any,idx:number)=><li key={idx} className="mono">{render(i)}</li>)}</ul>:<p className="muted">None</p>}</div>;
  return <><h1>Settlement reconciliation</h1><p className="muted">Paste a settlement CSV from the gateway/bank. SettleCore matches by payment reference and amount, then reports every discrepancy. The sample below intentionally contains one amount mismatch (demo_order_1044) and one unknown reference.</p>
  <div className="card"><textarea rows={9} value={csv} onChange={e=>setCsv(e.target.value)} className="mono"/>
  <div className="actions"><button className="primary" onClick={run}>Run reconciliation</button>
  <label className="upload">Upload CSV<input type="file" accept=".csv" hidden onChange={async e=>{const f=e.target.files?.[0];if(f)setCsv(await f.text())}}/></label></div></div>
  {r&&<><div className="grid4">
    <div className="card stat"><span>Matched</span><strong>{r.summary.matched}</strong><small>{inr(r.summary.matched_total_paise)}</small></div>
    <div className="card stat"><span>Amount mismatched</span><strong>{r.summary.amount_mismatched}</strong><small>needs investigation</small></div>
    <div className="card stat"><span>Missing in ledger</span><strong>{r.summary.missing_in_ledger}</strong><small>in settlement only</small></div>
    <div className="card stat"><span>Missing in settlement</span><strong>{r.summary.missing_in_settlement}</strong><small>in ledger only</small></div></div>
    <Section title="Matched" items={r.matched} render={(i:any)=>`${i.reference} — ${inr(i.amount_paise)}`}/>
    <Section title="Amount mismatched" items={r.amount_mismatched} render={(i:any)=>`${i.reference} — ledger ${inr(i.ledger_amount_paise)} vs settlement ${inr(i.settlement_amount_paise)} (diff ${inr(i.difference_paise)})`}/>
    <Section title="Missing in ledger" items={r.missing_in_ledger} render={(i:any)=>`${i.reference} — ${inr(i.settlement_amount_paise)}`}/>
    <Section title="Missing in settlement" items={r.missing_in_settlement} render={(i:any)=>`${i.reference} — ${inr(i.ledger_amount_paise)} (${i.status})`}/></>}</>;
}
function Webhooks({flash,fail}:{flash:any,fail:any}){
  const [d,setD]=useState<any>({endpoints:[],events:[]}); const [url,setUrl]=useState('https://example.com/webhooks/settlecore');
  const [keys,setKeys]=useState<any[]>([]); const [newKey,setNewKey]=useState('');
  const load=()=>{api('/api/webhooks').then(setD).catch(fail);api('/api/api-keys').then(r=>setKeys(r.api_keys))};
  useEffect(load,[]);
  const add=async(e:any)=>{e.preventDefault();try{const r=await api('/api/webhooks',{method:'POST',body:JSON.stringify({url})});flash(`Endpoint registered. Signing secret: ${r.endpoint.secret}`);load()}catch(x){fail(x)}};
  const replay=async(id:string)=>{try{await api(`/api/webhooks/events/${id}/replay`,{method:'POST',body:'{}'});flash('Replay attempted — see delivery attempts.');load()}catch(x){fail(x)}};
  const makeKey=async()=>{try{const r=await api('/api/api-keys',{method:'POST',body:JSON.stringify({name:'Dashboard key'})});setNewKey(r.api_key);load()}catch(x){fail(x)}};
  return <><h1>Webhooks & API keys</h1>
  <div className="card"><h2>Register webhook endpoint</h2><form className="inlineform" onSubmit={add}>
    <label className="grow">URL<input value={url} onChange={e=>setUrl(e.target.value)} required/></label><button className="primary">Register</button></form>
    <p className="muted">Events: payment.succeeded, payment.failed, refund.created. Each delivery is HMAC-SHA256 signed (<span className="mono">x-settlecore-signature</span>), retried up to 5 times with backoff, and replayable below.</p>
    <ul>{d.endpoints.map((e:any)=><li key={e.id} className="mono">{e.url}</li>)}</ul></div>
  <div className="card"><div className="rowhead"><h2>API keys</h2><button className="primary" onClick={makeKey}>Create API key</button></div>
    {newKey&&<p className="keybox mono">{newKey}<br/><small>Shown once — only its hash is stored. Use as X-Api-Key header.</small></p>}
    <ul>{keys.map((k:any)=><li key={k.id}><span className="mono">{k.prefix}…</span> {k.name} · created {new Date(k.created_at).toLocaleDateString('en-IN')}</li>)}</ul></div>
  <div className="card"><h2>Delivery attempts</h2><table><thead><tr><th>Event</th><th>Status</th><th>Attempts</th><th>Last error</th><th></th></tr></thead><tbody>
    {d.events.map((e:any)=><tr key={e.id}><td className="mono">{e.type}<br/><small>{new Date(e.created_at).toLocaleString('en-IN')}</small></td>
      <td><Badge s={e.status}/></td><td>{e.attempts}</td><td>{e.last_error||'—'}</td>
      <td><button onClick={()=>replay(e.id)}>Replay</button></td></tr>)}
    {d.events.length===0&&<tr><td colSpan={5} className="muted">No webhook events yet — complete a payment checkout.</td></tr>}</tbody></table></div></>;
}
function Audit(){
  const [rows,setRows]=useState<any[]>([]); useEffect(()=>{api('/api/audit-logs').then(r=>setRows(r.audit_logs))},[]);
  return <><h1>Audit log</h1><p className="muted">Every key action is recorded with actor and timestamp — who did what, when.</p>
  <div className="card"><table><thead><tr><th>Action</th><th>Actor</th><th>Entity</th><th>Details</th><th>Time</th></tr></thead><tbody>
  {rows.map(r=><tr key={r.id}><td className="mono">{r.action}</td><td>{r.actor}</td><td className="mono">{r.entity}</td><td className="mono small">{r.details}</td><td>{new Date(r.created_at).toLocaleString('en-IN')}</td></tr>)}
  </tbody></table></div></>;
}
createRoot(document.getElementById('root')!).render(<App/>);
