// @vitest-environment jsdom
import { Editor } from '@tiptap/core';
import { afterEach, describe, expect, it } from 'vitest';
// Gemeinsam mit HtmlContentSanitizerTest im Backend (ADR-027 Kapitel 8)
import vocabulary from '../../../../backend/src/test/resources/content/vocabulary.json';
import { editorExtensions } from './extensions';
import { editorHtml, formatHtml } from './html';

let editor: Editor;

function load(html: string): string {
  editor = new Editor({ extensions: editorExtensions(), content: html });
  return editorHtml(editor);
}

afterEach(() => editor?.destroy());

describe('Vokabular', () => {
  it.each(vocabulary)('bleibt im Editor unverändert: %s', (html) => {
    expect(load(html)).toBe(html);
  });

  it.each(vocabulary)('übersteht die Quelltext-Ansicht: %s', (html) => {
    expect(load(formatHtml(html))).toBe(html);
  });
});

describe('fremdes HTML', () => {
  it.each([
    ['<h1>A</h1><h6>B</h6>', '<h2>A</h2><h4>B</h4>'],
    ['<p style="color:red" class="x">a <b>b</b> <u>c</u></p>', '<p>a <strong>b</strong> c</p>'],
    ['<p><a href="https://a.b" target="_blank" rel="nofollow">a</a></p>', '<p><a href="https://a.b">a</a></p>'],
    ['<p><a href="javascript:alert(1)">a</a></p>', '<p>a</p>'],
    [
      '<table><colgroup><col></colgroup><thead><tr><th align="right">A</th></tr></thead><tbody><tr><td style="width:9px">1</td></tr></tbody></table>',
      '<table><tbody><tr><th><p>A</p></th></tr><tr><td><p>1</p></td></tr></tbody></table>',
    ],
  ])('%s', (html, expected) => {
    expect(load(html)).toBe(expected);
  });
});

describe('editorHtml', () => {
  it('ist leer ohne Eingabe', () => {
    expect(load('')).toBe('');
    expect(load('<p></p>')).toBe('');
  });

  it('behält ein einzelnes Bild', () => {
    expect(load('<img src="/media/a.jpg" alt="">')).toBe('<img src="/media/a.jpg" alt="">');
  });
});
