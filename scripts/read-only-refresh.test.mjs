import {readFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
import test from 'node:test';

const source = await readFile(new URL('../src/main/resources/static/read-only-refresh.js', import.meta.url), 'utf8');
const {installReadOnlyRefresh} = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'));

function fixture() {
  const events = {};
  const doc = {hidden: false, activeElement: null,
    addEventListener(type, callback) { events[type] = callback; },
    removeEventListener(type) { delete events[type]; }};
  const form = {};
  const input = {value: 'unsaved draft', closest: () => form};
  let tick, reloads = 0, cancelled = false, message;
  const refresh = installReadOnlyRefresh({document: doc, schedule(callback) { tick = callback; return 7; },
    cancel(id) { assert.equal(id, 7); cancelled = true; }, reload() { reloads++; }, report(text) { message = text; }});
  return {doc, events, input, form, refresh, tick: () => tick(),
    get reloads() { return reloads; }, get cancelled() { return cancelled; }, get message() { return message; }};
}
test('edited input remains and refresh pauses after focus moves elsewhere', () => {
  const f = fixture(); f.events.input({target: f.input}); f.doc.activeElement = null; f.tick();
  assert.equal(f.reloads, 0); assert.equal(f.input.value, 'unsaved draft'); assert.match(f.message, /일시 정지/);
  f.events.reset({target: f.form}); f.tick(); assert.equal(f.reloads, 1);
});
test('hidden page, focused form, contenteditable and submission do not reload', () => {
  const f = fixture(); f.doc.hidden = true; f.tick(); assert.equal(f.reloads, 0);
  f.doc.hidden = false; f.doc.activeElement = f.input; f.tick(); assert.equal(f.reloads, 0);
  f.doc.activeElement = {isContentEditable: true}; f.tick(); assert.equal(f.reloads, 0);
  f.doc.activeElement = null; f.events.submit(); f.tick(); assert.equal(f.reloads, 0);
});
test('multiple edited forms and change events require all resets; stop removes listeners', () => {
  const f = fixture(); const otherForm = {};
  f.events.input({target: f.input}); f.events.change({target: {closest: () => otherForm}});
  f.events.reset({target: f.form}); f.tick(); assert.equal(f.reloads, 0);
  f.events.reset({target: otherForm}); f.tick(); assert.equal(f.reloads, 1);
  f.refresh.stop(); assert.equal(f.cancelled, true); assert.deepEqual(f.events, {});
  f.tick(); assert.equal(f.reloads, 1);
});
