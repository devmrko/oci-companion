import {readFile} from 'node:fs/promises';
import test from 'node:test';
import assert from 'node:assert/strict';
const source=await readFile(new URL('../src/main/resources/static/value-format.js',import.meta.url),'utf8');
const {prettyJson,formatValue,displayTimestamp,MAX_JSON_LENGTH,MAX_JSON_DEPTH}=await import('data:text/javascript;base64,'+Buffer.from(source).toString('base64'));
test('formatting retains huge integers, duplicate keys, escapes, exponents, negative zero and Unicode',()=>{
 const raw=String.raw`{"id":900719925474099312345,"same":1,"same":2,"n":-0,"e":1.2300e+20,"ko":"한글 😀","text":"quote\" slash\\ braces{}","u":"\u0041"}`;
 const r=prettyJson(raw);assert.equal(r.state,'json');
 assert.equal(r.text,String.raw`{
  "id": 900719925474099312345,
  "same": 1,
  "same": 2,
  "n": -0,
  "e": 1.2300e+20,
  "ko": "한글 😀",
  "text": "quote\" slash\\ braces{}",
  "u": "\u0041"
}`);
});
test('complete JSON objects and arrays indent and empty values remain explicit',()=>{
 const r=prettyJson('{"items":[{},[],null,false,0,""]}');assert.equal(r.state,'json');assert.deepEqual(JSON.parse(r.text),{items:[{},[],null,false,0,'']});
 assert.equal(prettyJson('[]').text,'[]');assert.equal(prettyJson('{}').text,'{}');
});
test('prefix JSON, multiple JSON events and non JSON log lines retain their text',()=>{
 const raw='2026-11-30 [INFO] snapshot: {"a":[1,2]} trailing\nplain log\nsecond: [1,{"b":true}]';
 const r=formatValue(raw,'log');assert.equal(r.formatted,2);assert.equal(r.invalid,0);assert.match(r.text,/2026-11-30 \[INFO\] snapshot: \{\n/);assert.match(r.text,/ trailing\nplain log\nsecond:/);
 assert.equal(formatValue('[INFO] class V1Deployment { apiVersion: apps/v1 }','log').state,'plain');
});
test('truncated, invalid, oversized and deeply nested JSON remain unchanged',()=>{
 for(const raw of ['{"a":"cut','{"a":1,}','{"a":undefined}','{"a":"bad\\x"}'])assert.deepEqual(prettyJson(raw),{state:'invalid',text:raw});
 const raw='snapshot: {"message":"truncated';const r=formatValue(raw,'log');assert.equal(r.text,raw);assert.equal(r.invalid,1);
 for(const raw of ['[ '.repeat(MAX_JSON_DEPTH+1)+'0'+']'.repeat(MAX_JSON_DEPTH+1),'["'+'x'.repeat(MAX_JSON_LENGTH)+'"]'])assert.equal(prettyJson(raw).state,'limit');
});
test('multiline JSON inside Java dumps formats while class braces remain plain',()=>{
 const raw='class V1Deployment {\n  metadata: class V1ObjectMeta {\n    annotations: {last-applied={\n "apiVersion":"v1",\n "id":900719925474099312345\n}}\n  }\n}';
 const r=formatValue(raw,'log');assert.equal(r.formatted,1);assert.equal(r.invalid,0);assert.match(r.text,/last-applied=\{\n  "apiVersion": "v1",\n  "id": 900719925474099312345\n\}/);
 assert.equal(formatValue('class V1Deployment {\n metadata: class V1ObjectMeta {\n  name: api\n }\n}','log').state,'plain');
 const many='{} '.repeat(1025);assert.equal(formatValue(many,'log').state,'limit');assert.equal(formatValue(many,'log').text,many);
});
test('commands, YAML and input text are not treated as embedded JSON in auto/plain mode',()=>{
 const raw='curl --data \'{"x":1}\' https://example.invalid';assert.equal(formatValue(raw).text,raw);assert.equal(formatValue(raw).state,'plain');
 assert.equal(formatValue('{"x":1}','plain').text,'{"x":1}');assert.equal(formatValue('apiVersion: apps/v1').state,'plain');
});
test('timestamps retain fractional seconds and timezone without interpreting them as local time',()=>{
 assert.equal(displayTimestamp('2026-11-30T06:57:43.551123456Z'),'2026-11-30\n06:57:43.551123456 UTC');
 assert.equal(displayTimestamp('2026-11-30T15:57:43+09:00'),'2026-11-30\n15:57:43+09:00');assert.equal(displayTimestamp('UNKNOWN'),'UNKNOWN');
});
