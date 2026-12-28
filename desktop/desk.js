const $ = id => document.getElementById(id)
const dialog = document.querySelector('dialog')
const token = location.hash.slice(1) || sessionStorage.getItem('desk')
history.replaceState(null, '', '/')
sessionStorage.setItem('desk', token)
let tab = 'goals', state
const names = {goals:'Daily goals', todos:'To-dos', books:'Books', plan:'90 Days of Technical Mastery'}
function element(type, text, parent) {
  const el = document.createElement(type)
  el.textContent = text
  parent.append(el)
  return el
}
async function request(body = {}) {
  const response = await fetch('/desk', {method:'POST', headers:{
    Authorization:'Bearer '+token, 'Content-Type':'application/json'
  },body:JSON.stringify(body)})
  if (!response.ok) throw Error(response.status===409 ? 'Data changed. Copy your edits, refresh and retry.' :
    response.status===403 ? 'Open the private link printed by the server.' : 'Could not save. Check the fields and server.')
  state = await response.json()
  render()
}
function render() {
  $('heading').textContent = names[tab]
  document.querySelectorAll('nav button').forEach(el=>el.setAttribute('aria-pressed',el.dataset.kind===tab))
  $('add').hidden = tab==='plan' || !state
  $('plan').hidden = tab!=='plan'
  $('list').replaceChildren()
  if (!state) return
  $('status').textContent = state.conflict ? 'Conflict in '+state.conflict.split('/')[0]+'. Copy any edits you need, then choose Use phone on the flagged card and sync again.' :
    'Saved locally. Use Settings → Local PC → Sync now on your phone to exchange changes.'
  if(tab==='plan') return
  const items = state.data[tab]
  if (!items.length) element('p','Add your first entry or sync from your phone.', $('list'))
  for (const row of items) {
    const card = element('article','',$('list'))
    const key = tab+'/'+row.id
    const book = tab==='books'
    element('small',book ? (row.finished?'Finished':'Page '+row.page+(row.pages?' of '+row.pages:'')) :
      (row.completed?'Done · ':'')+(row.dateIso||row.dueDateIso||'Undated'),card)
    element('h3',book?row.title:row.text,card)
    if(book) element('small',row.author,card)
    element('p',row.notes||row.note||'',card)
    element('button','Edit',card).onclick=()=>edit(row)
    if(state.conflict===key) element('button','Use phone',card).onclick=()=>{
      if(confirm('Discard the PC change to this entry? Sync again to load the phone copy.'))
        request({rev:state.rev,key,revert:true}).catch(showError)
    }
  }
}
function edit(row={}) {
  const rev=state.rev, key=tab+'/'+(row.id||crypto.randomUUID())
  $('error').textContent=''
  $('title').textContent=names[tab]
  $('fields').replaceChildren()
  const fields=tab==='books' ? [['title','Title'],['author','Author'],['page','Current page','number'],
    ['pages','Pages (0 if unknown)','number'],['notes','Reading notes','textarea'],['finished','Finished','checkbox']] :
    [['text','Task'],...(tab==='goals'?[['dateIso','Date','date']]:[]),['note','Notes','textarea'],['completed','Done','checkbox']]
  const controls=fields.map(([name,label,type='text'])=>{
    const box=element('label',label+' ',$('fields'))
    const input=element(type==='textarea'?'textarea':'input','',box)
    if(type!=='textarea') input.type=type
    if(type==='checkbox') input.checked=!!row[name]
    else if(type==='number') {input.min=0;input.max=9999999;input.value=row[name]||0}
    else input.value=row[name]||''
    input.required=['title','text','dateIso'].includes(name)
    return [name,input]
  })
  $('editor').onsubmit=async e=>{
    e.preventDefault()
    const item=Object.fromEntries(controls.map(([name,el])=>[name,el.type==='checkbox'?el.checked:el.type==='number'?Number(el.value):el.value]))
    $('save').disabled=true
    try {await request({rev,key,item});dialog.close()} catch(err){$('error').textContent=err.message}
    finally {$('save').disabled=false}
  }
  dialog.showModal()
}
function showError(error){$('status').textContent=error.message}
$('add').onclick=()=>edit()
$('cancel').onclick=()=>dialog.close()
$('refresh').onclick=()=>request().catch(showError)
document.querySelectorAll('nav button').forEach(el=>el.onclick=()=>{tab=el.dataset.kind;render()})
$('file').onchange=async e=>{
  try {
    const days=JSON.parse(await e.target.files[0].text())
    if(!Array.isArray(days)||days.length!==91) throw Error()
    $('days').replaceChildren()
    for(const day of days) element('option',day.title,$('days'))
    $('days').onchange=()=>{$('lesson').textContent=days[$('days').selectedIndex].body}
    $('days').onchange()
  } catch { $('lesson').textContent='Choose the supplied Mastery.json file.' }
}
render()
request().catch(showError)
