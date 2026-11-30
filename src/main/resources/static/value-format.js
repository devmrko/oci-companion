/** Display-only JSON formatting: retain every non-whitespace token verbatim. */
export const MAX_JSON_LENGTH = 262144;
export const MAX_JSON_DEPTH = 128;

export function prettyJson(raw) {
  if (raw.length > MAX_JSON_LENGTH) return {state:'limit', text:raw};
  const token = /\s+|"(?:\\(?:["\\/bfnrt]|u[\da-fA-F]{4})|[^"\\\u0000-\u001f])*"|-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?|true|false|null|[{}\[\],:]/gy;
  const tokens=[]; let offset=0, depth=0, maxDepth=0;
  while (offset < raw.length) {
    token.lastIndex=offset; const match=token.exec(raw);
    if (!match) return {state:'invalid',text:raw};
    offset=token.lastIndex; const value=match[0]; if (/^\s/.test(value)) continue;
    if (value==='{' || value==='[') { if (++depth>MAX_JSON_DEPTH) return {state:'limit',text:raw};maxDepth=Math.max(depth,maxDepth); }
    if (value==='}' || value===']') depth--;
    tokens.push(value);
  }
  // Validate grammar only. Never serialize this parsed value: large numbers and duplicate keys matter.
  try { JSON.parse(raw); } catch { return {state:'invalid',text:raw}; }
  if (!['{','['].includes(tokens[0])) return {state:'plain',text:raw};
  if(raw.length+tokens.length*(2*maxDepth+1)>MAX_JSON_LENGTH*4)return {state:'limit',text:raw};
  let indent=0; const out=[]; const newline=()=>out.push('\n'+'  '.repeat(indent));
  for (let i=0;i<tokens.length;i++) {
    const t=tokens[i];
    if (t==='{' || t==='[') {out.push(t);indent++;if(tokens[i+1]!=='}'&&tokens[i+1]!==']')newline();}
    else if (t==='}' || t===']') {indent--;if(tokens[i-1]!=='{'&&tokens[i-1]!=='[')newline();out.push(t);}
    else if (t===',') {out.push(t);newline();}
    else if (t===':') out.push(': ');
    else out.push(t);
  }
  return {state:'json',text:out.join('')};
}

function candidateStart(line, from) {
  for(let i=from;i<line.length;i++) {
    if(line[i]==='{' && /^\s*(?:"|}|$)/.test(line.slice(i+1))) return i;
    if(line[i]==='[' && /^\s*(?:[\[{\]"\d-]|true\b|false\b|null\b|$)/.test(line.slice(i+1))) return i;
  }
  return -1;
}
function candidateEnd(line,start) {
  let depth=0,quoted=false,escaped=false;
  for(let i=start;i<line.length;i++) {
    const c=line[i];
    if(quoted){if(escaped)escaped=false;else if(c==='\\')escaped=true;else if(c==='"')quoted=false;continue;}
    if(c==='"')quoted=true;
    else if(c==='{'||c==='[')depth++;
    else if(c==='}'||c===']'){if(--depth===0)return i+1;}
  }
  return -1;
}
export function formatValue(raw, mode='auto') {
  if (mode==='plain') return {state:'plain',text:raw,formatted:0,invalid:0};
  if (raw.length>MAX_JSON_LENGTH) return {state:'limit',text:raw,formatted:0,invalid:0};
  const trimmed=raw.trim();
  if (trimmed.startsWith('{')||trimmed.startsWith('[')) {
    const whole=prettyJson(trimmed);
    if(whole.state==='json')return {...whole,formatted:1,invalid:0};
    if(mode!=='log')return {...whole,text:raw,formatted:0,invalid:whole.state==='invalid'?1:0};
  } else if(mode!=='log')return {state:'plain',text:raw,formatted:0,invalid:0};
  let formatted=0,invalid=0,limited=false;
  let cursor=0,attempts=0; const output=[];
  while(attempts++<1024) {
      const start=candidateStart(raw,cursor);if(start<0)break;
      const end=candidateEnd(raw,start);
      if(end<0){invalid++;break;}
      const pretty=prettyJson(raw.slice(start,end));
      output.push(raw.slice(cursor,start),pretty.text);cursor=end;
      if(pretty.state==='json')formatted++;
      else {invalid++;limited ||= pretty.state==='limit';}
  }
  output.push(raw.slice(cursor));
  if(limited || attempts>1024&&candidateStart(raw,cursor)>=0)return {state:'limit',text:raw,formatted:0,invalid};
  return {state:formatted?'json':invalid?'invalid':'plain',text:output.join(''),formatted,invalid};
}

export function displayTimestamp(raw) {
  return /^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d+)?(?:Z|[+-]\d\d:\d\d)$/.test(raw)
    ? raw.replace('T','\n').replace(/Z$/,' UTC') : raw;
}
