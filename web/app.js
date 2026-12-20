'use strict';
const $=s=>document.querySelector(s), main=$('main'), modal=$('dialog');
const escapeHTML=s=>String(s??'').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
let token='', admin=false, page=0, data={}, dept='', date='', search='', timer;
const today=()=>new Date(Date.now()+28800000).toISOString().slice(0,10);
let month=today().slice(0,7);
const art=`<svg aria-hidden="true" viewBox="0 0 480 235">
<defs><pattern id="windows" width="29" height="30" patternUnits="userSpaceOnUse"><rect x="5" y="4" width="17" height="19" rx="3" fill="#78babd"/></pattern></defs>
<circle cx="264" cy="145" r="135" fill="#fff" opacity=".48"/>
<circle cx="96" cy="73" r="24" fill="#ffd58b"/><path d="M0 201Q78 111 214 191T480 136V235H0" fill="#addfd5"/>
<path d="M85 225V118H371V225" fill="#fbfefe"/><path fill="url(#windows)" d="M92 130H366V207H92z"/>
<rect x="170" y="48" width="132" height="183" rx="5" fill="#fff"/>
<rect x="162" y="44" width="148" height="10" rx="4" fill="#308e90"/>
<path d="M235 66V102M217 84H253" stroke="#099587" stroke-width="12"/>
<path fill="url(#windows)" d="M180 117H292V175H180z"/>
<path fill="#3f949d" d="M206 234V183H266V234"/><path d="M236 183V235" stroke="white" stroke-width="3"/>
<rect x="191" y="177" width="90" height="11" rx="4" fill="#126e74"/>
<g fill="#4bb39f"><ellipse cx="65" cy="170" rx="25" ry="47"/><ellipse cx="394" cy="153" rx="26" ry="56"/></g>
<path stroke="#287d76" stroke-width="5" d="M65 165V230M394 140V232"/>
<path d="M0 223Q55 179 188 235H0M480 205Q413 183 304 235H480" fill="#73cbb1"/>
<path d="M338 53h26m-13-13v26M126 108h16m-8-8v16" stroke="#fff" stroke-width="6" stroke-linecap="round"/></svg>`;
function hero(title,note){
 return `<section class="hero"><div><span class="eyebrow">PEGASUS &nbsp; / &nbsp; HOSPITAL</span><h1>${escapeHTML(title)}</h1><p>${note}</p></div>${art}</section>`;
}
function notify(message){
 clearTimeout(timer);
 const box=$('#toast');
 box.textContent=message; box.hidden=false;
 timer=setTimeout(()=>box.hidden=true,3700);
}
async function api(action,body={},download=''){
 const response=await fetch('/api/'+action,{method:'POST',headers:{'X-Session':token,'Content-Type':'application/json'},body:JSON.stringify(body)});
 if(!response.ok){
  const error=await response.json();
  if(error==='请重新登录') login();
  throw Error(error);
 }
 if(!download) return response.json();
 const a=document.createElement('a');
 a.href=URL.createObjectURL(await response.blob()); a.download=download; a.click();
 setTimeout(()=>URL.revokeObjectURL(a.href),5000);
 notify('已生成 '+download);
}
function fail(error){
 const box=$('dialog .error');
 if(modal.open && box) box.textContent=error.message;
 else notify(error.message);
}
window.onunhandledrejection=e=>fail(e.reason);
function input(name,label,value='',type='text',attrs='required'){
 return `<label>${label}<input name="${name}" type="${type}" value="${escapeHTML(value)}" ${attrs}></label>`;
}
function button(title,call,cls='soft'){
 return `<button type="button" class="${cls}" onclick="${call}">${escapeHTML(title)}</button>`;
}
function popup(title,content,submit,fn){
 modal.innerHTML=`<form><h2>${title}</h2>${content}<p class="error"></p><div class="row between">${button('返回','modal.close()','link')}<button class="primary">${submit}</button></div></form>`;
 modal.showModal();
 $('dialog form').onsubmit=async e=>{
  e.preventDefault();
  const submitter=e.submitter;
  submitter.disabled=true;
  try{
   const message=await fn(Object.fromEntries(new FormData(e.target)));
   modal.close();
   if(token) await home();
   if(message) notify(message);
  }catch(error){fail(error)}finally{submitter.disabled=false}
 };
}
function login(mode='patient'){
 modal.close(); token=''; page=0; dept=date=search='';
 $('nav').innerHTML=''; $('#account').textContent='门诊预约服务';
 const manager=mode==='admin', register=mode==='register';
 main.innerHTML=`<div class="auth">${hero('让就诊，从容一点。','查询出诊安排，在线预约，随时查看就诊记录。')}
 <form class="card"><div class="row between"><h2>${manager?'院方登录':register?'患者注册':'患者登录'}</h2>${button(manager||register?'返回登录':'院方入口',manager||register?'login()':"login('admin')",'link')}</div>
 ${manager?'':input('pid','患者 ID','','text','required placeholder="10 位数字" pattern="[0-9]{10}"')}
 ${register?input('card','身份 ID','','text','required placeholder="18 位数字，须年满 10 周岁"')+personal():''}
 ${input('password','密码','','password','required minlength="4" placeholder="至少 4 位"')}
 <button class="primary">${register?'注册账号':'登录'}</button>
 ${manager||register?'':button('首次使用？注册患者账号',"login('register')")}</form></div>`;
 $('main form').onsubmit=async e=>{
  e.preventDefault();
  const body=Object.fromEntries(new FormData(e.target));
  if(register){
   const message=await api('register',body);
   login(); $('[name=pid]').value=body.pid; notify(message);
  }else{
   if(manager)body.pid='admin';
   token=await api('login',body); admin=manager; await home();
  }
 };
}
function personal(p={}){
 return `<div class="fields">${input('pname','姓名',p.pname)}<label>性别<select name="sex"><option value="M">男</option><option value="F" ${p.sex==='F'?'selected':''}>女</option></select></label></div>`+input('phone','手机号',p.phone,'tel');
}
async function go(index){page=index;await home()}
async function home(){
 data=await api('home');
 const tabs=admin?['医生与排班','数据中心']:['预约挂号','我的预约','个人资料'];
 $('nav').innerHTML=tabs.map((s,i)=>button(s,'go('+i+')',i===page?'on':'')).join('');
 $('#account').innerHTML=escapeHTML(admin?'医院管理':data.self.pname)+button('退出','logout()','link');
 if(admin && page) return reports();
 if(page===1) return historyPage();
 if(page===2) return profile();
 const dates=[...new Set(data.slots.map(s=>s.visit.slice(0,10)))];
 if(!dates.includes(date))date=dates[0]||'';
 const depts=[...new Set(data.doctors.map(d=>d.dept))];
 if(!depts.includes(dept))dept='';
 main.innerHTML=hero(admin?'门诊工作台':data.self.pname+'，您好',admin?'管理医生档案和出诊号源，或前往数据中心批量导入。':'每个号源 30 分钟，请至少提前 30 分钟取消预约。')+
 `<div class="row between bar"><h2>${tabs[0]}</h2><input type="search" value="${escapeHTML(search)}" placeholder="搜索医生姓名或专长" oninput="search=this.value;cards()">${admin?button('＋ 添加医生','doctor()','primary'):''}</div>
 <div class="row times">${['',...depts].map((d,i)=>button(d||'全部科室','filterDept('+i+')',d===dept?'primary':'')).join('')}</div>
 <div class="row bar"><b>出诊日期</b><select style="width:auto" onchange="date=this.value;cards()">${dates.map(d=>`<option ${d===date?'selected':''}>${d}</option>`).join('')}</select><small>北京时间</small></div><div class="grid" id="cards"></div>`;
 cards();
}
function filterDept(i){dept=['',...new Set(data.doctors.map(d=>d.dept))][i];home()}
function cards(){
 $('#cards').innerHTML=data.doctors.map((d,i)=>{
  if((dept && d.dept!==dept)||!(d.dname+d.specialty).includes(search.trim()))return '';
  const slots=data.slots.filter(s=>s.did===d.did&&s.visit.startsWith(date));
  return `<article class="card stack"><div class="row between"><div class="person"><div class="avatar">${escapeHTML(d.dname[0])}</div><div><h3>${escapeHTML(d.dname)}</h3><small>医生 · ${d.did}</small></div></div><span class="badge">${escapeHTML(d.dept)}</span></div>
  <p>擅长　${escapeHTML(d.specialty)}</p><hr><div class="times">${slots.map(s=>button(s.visit.slice(11)+(s.availability==='已约满'?' 满':''),'slot('+s.sid+')',s.availability==='已约满'?'tag':'soft')).join('')||'<small>当日暂无排班</small>'}</div>
  ${admin?'<div class="row">'+button('编辑医生','doctor('+i+')','')+button('添加排班','slot(0,'+i+')')+button('删除','removeDoctor('+i+')','link danger')+'</div>':''}</article>`;
 }).join('')||'<p class="empty">没有匹配的医生</p>';
}
function slot(id,i){
 const s=data.slots.find(x=>Number(x.sid)===id);
 const d=s?data.doctors.find(x=>x.did===s.did):data.doctors[i];
 const info=`<p>${escapeHTML(d.dept)}　${escapeHTML(d.dname)} 医生</p>`;
 if(!admin){
  if(s.availability==='已约满')return notify('该号源已约满');
  return popup('确认预约',info+'<h3>'+s.visit+'</h3><p>开诊前不足 30 分钟将无法取消。</p>','确认挂号',()=>api('book',s));
 }
 popup(s?'调整排班':'添加排班',info+input('visit','出诊时间 · 整点或半点',s?s.visit.replace(' ','T'):(date||today())+'T09:00','datetime-local','required step="1800"')+(s?button('删除此排班','deleteSlot('+id+')','danger'):''),'保存排班',p=>{
  date=p.visit.slice(0,10);
  return api(s?'change':'add',{did:d.did,sid:id,visit:p.visit.replace('T',' ')});
 });
}
function deleteSlot(id){popup('删除排班','仅可删除无预约历史的排班。','确认删除',()=>api('delete',{sid:id}))}
function removeDoctor(i){popup('删除医生','仅可删除无排班的医生。','确认删除',()=>api('remove',{did:data.doctors[i].did}))}
function doctor(i){
 const d=data.doctors[i]||{};
 popup(d.did?'编辑医生':'添加医生',input('did','医生 ID · 8 位数字',d.did,'text',d.did?'readonly':'required')+input('dname','姓名',d.dname)+input('dept','科室',d.dept)+input('specialty','专长',d.specialty)+input('password',d.did?'新密码（留空保留）':'密码','','password',d.did?'':'required'),'保存',p=>api(d.did?'edit':'create',p));
}
async function logout(){await api('logout');login()}
function profile(){
 const p=data.self;
 main.innerHTML=`<form class="card stack" style="max-width:570px;margin:auto"><h2>个人资料</h2><p>患者 ID 与身份 ID 注册后不可修改。</p>${input('','患者 ID',p.pid,'text','disabled')+input('','身份 ID',p.card,'text','disabled')+personal(p)+input('password','新密码（留空保留）','','password','')}<button class="primary">保存修改</button>${button('注销账号','closeAccount()','link danger')}</form>`;
 $('main form').onsubmit=async e=>{e.preventDefault();notify(await api('profile',Object.fromEntries(new FormData(e.target))));await home()};
}
function closeAccount(){popup('注销账号','注销后无法登录或重复注册，既往预约记录将保留。','确认注销',async()=>{const msg=await api('close');login();return msg})}
function historyPage(){
 main.innerHTML='<div class="stack"><h2>我的预约</h2>'+ (data.history.map(r=>`<div class="card row between"><div><h3>${r.visit}　${escapeHTML(r.dname)} · ${escapeHTML(r.dept)}</h3><p>预约号　${r.aid}</p></div><span class="badge">${r.state}</span>${r.state==='已预约'?button('取消预约','cancelBooking('+r.aid+')',''):''}</div>`).join('')||'<p>暂无预约记录</p>')+'</div>';
}
function cancelBooking(aid){popup('取消预约','预约号 '+aid+'，取消后将释放号源。','确认取消',()=>api('cancel',{aid}))}
async function reports(){
 const rows=await api('preview',{month});
 main.innerHTML=`<div class="stack"><h2>数据中心</h2><section class="card stack"><h3>批量导入</h3><p>仅限新医生，每行一个号源。使用 .xls 模板，每批最多 500 行，任一行错误将撤销整批。</p>
 <div class="row">${button('下载模板',"api('sample',{},'sample.xls')")}<input style="width:auto;max-width:100%" type="file" accept=".xls">${button('开始导入','upload()','primary')}</div></section>
 <section class="card stack"><div class="row between"><h3>门诊记录 · ${rows.length} 条</h3><input style="width:auto" type="month" value="${month}" onchange="if(this.value){month=this.value;reports()}">
 ${button('导出 XLS',"download('xls')")+button('生成 PDF 月报',"download('pdf')",'primary')}</div>
 <div class="scroll"><table><thead><tr>${['预约号','患者 ID','医生','科室','出诊时间','状态'].map(s=>'<th>'+s+'</th>').join('')}</tr></thead><tbody>${rows.map(r=>'<tr>'+['aid','pid','dname','dept','visit','state'].map(k=>'<td>'+escapeHTML(r[k])+'</td>').join('')+'</tr>').join('')}</tbody></table></div></section></div>`;
}
function download(type){return api(type,{month},'FM-'+month+'.'+type)}
function upload(){
 const file=$('[type=file]').files[0];
 if(!file||file.size>2000000)return notify('请选择 2 MB 以内的 xls 文件');
 const reader=new FileReader();
 reader.onload=async()=>{notify(await api('import',{file:reader.result.split(',')[1]}));await home()};
 reader.readAsDataURL(file);
}
login();
