import {formatValue,displayTimestamp} from './value-format.js';

const states=new WeakMap();
const matches=(root,selector)=>[...(root.matches?.(selector)?[root]:[]),...root.querySelectorAll(selector)];
const button=(label,action)=>{const b=document.createElement('button');b.type='button';b.className='ui-button ui-value-button';b.textContent=label;b.addEventListener('click',action);return b;};
async function copy(text,status) {
  try{await navigator.clipboard.writeText(text);status.textContent='복사했습니다.';}
  catch{status.textContent='복사 권한이 없습니다. 값을 선택해 복사하세요.';}
}
function renderPre(pre) {
  if(pre.closest('[data-value-format="plain"]'))return;
  let state=states.get(pre);const current=pre.textContent;
  if(state && current===state.display){state.toolbar.hidden=pre.hidden;return;}
  const result=formatValue(current,pre.dataset.valueFormat||'auto');
  if(result.state==='plain') {if(state){state.toolbar.remove();states.delete(pre);}return;}
  if(!state){
    const toolbar=document.createElement('div');toolbar.className='ui-value-toolbar';
    const note=document.createElement('span');note.className='small muted';note.setAttribute('role','status');
    state={toolbar,note,raw:current,formatted:result.text,original:false,display:''};
    state.toggle=button('원문 보기',()=>{state.original=!state.original;state.display=state.original?state.raw:state.formatted;pre.textContent=state.display;state.toggle.textContent=state.original?'정렬 보기':'원문 보기';state.note.textContent=state.original?'원문 보기':state.summary;});
    const copyButton=button('원문 복사',()=>copy(state.raw,note));toolbar.append(note,state.toggle,copyButton);pre.before(toolbar);states.set(pre,state);
  }
  state.raw=current;state.formatted=result.text;
  state.summary=result.state==='limit'?'크기·깊이 제한 · 원문 유지':result.invalid?`JSON 형식 확인 필요 ${result.invalid}건 · 불완전한 부분은 원문 유지`:`JSON ${result.formatted}개 · 정렬 보기`;
  state.note.textContent=state.original?'원문 보기':state.summary;
  state.toggle.hidden=!result.formatted;state.toggle.textContent=state.original?'정렬 보기':'원문 보기';
  state.display=state.original||!result.formatted?current:result.text;pre.textContent=state.display;
  state.toolbar.hidden=pre.hidden;pre.classList.add('ui-code-output');
}
function identifiers(root) {
  for(const target of matches(root,'[data-value-kind="identifier"]')) {
    const previous=states.get(target);
    if(previous?.kind==='identifier'&&previous.code.parentElement===target)continue;
    const raw=target.textContent;
    if(!raw.trim()){target.textContent='—';continue;}
    const code=document.createElement('code');code.className='ui-identifier';code.textContent=raw;
    const tools=document.createElement('div');tools.className='ui-value-tools';
    const note=document.createElement('span');note.className='small muted';note.setAttribute('role','status');
    const b=button('복사',()=>copy(raw,note));b.setAttribute('aria-label','전체 값 복사');tools.append(b,note);
    target.replaceChildren(code,tools);states.set(target,{kind:'identifier',code,display:raw});
  }
}
function timestamps(root) {
  for(const target of matches(root,'[data-value-kind="timestamp"]')){
    const raw=target.textContent;if(states.get(target)?.display===raw)continue;
    if(target.childElementCount)continue;
    const text=displayTimestamp(raw);if(text===raw)continue;
    target.title=raw;target.textContent=text;target.classList.add('ui-timestamp');states.set(target,{display:text});
  }
}
function tables(root) {
  for(const table of matches(root,'table.data-table')) {
    const region=table.closest('.table-scroll');if(!region)continue;
    if(!region.hasAttribute('tabindex'))region.tabIndex=0;
    if(!region.hasAttribute('aria-label'))region.setAttribute('aria-label','표 · 가로로 이동해 전체 열 확인');
  }
}
function scan(root=document) {
  if(root.matches?.('pre'))renderPre(root);
  for(const pre of root.querySelectorAll?.('pre')||[])renderPre(pre);
  identifiers(root);timestamps(root);tables(root);
}
scan();
const pending=new Set();let scheduled=false;
new MutationObserver(records=>{
  for(const record of records){
    const el=record.target.nodeType===Node.TEXT_NODE?record.target.parentElement:record.target;
    const pre=el.closest?.('pre');if(pre)pending.add(pre);
    const value=el.closest?.('[data-value-kind]');if(value&&!el.closest?.('.ui-value-tools'))pending.add(value);
    if(record.type==='childList')for(const added of record.addedNodes)if(added.nodeType===Node.ELEMENT_NODE&&!added.closest('.ui-value-toolbar,.ui-value-tools'))pending.add(added);
    if(record.type==='attributes'&&el.matches('pre'))pending.add(el);
  }
  if(!scheduled&&pending.size){scheduled=true;queueMicrotask(()=>{scheduled=false;const nodes=[...pending];pending.clear();for(const node of nodes)if(node.isConnected)scan(node);});}
}).observe(document.body,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['hidden']});
