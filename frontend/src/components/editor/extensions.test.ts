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
    ['<p style="color:red" class="x">a <b>b</b> <font>c</font></p>', '<p>a <strong>b</strong> c</p>'],
    ['<p data-align="justify">a <span data-color="red">b</span></p>', '<p>a b</p>'],
    ['<div data-callout="evil"><p>a</p></div>', '<p>a</p>'],
    ['<figure><img src="/media/a.jpg" alt=""></figure>', '<img src="/media/a.jpg" alt="">'],
    [
      '<figure><img src="/media/a.jpg" alt=""><figcaption>Ein <b>Bild</b></figcaption></figure>',
      '<figure><img src="/media/a.jpg" alt=""><figcaption>Ein Bild</figcaption></figure>',
    ],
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

describe('Befehle', () => {
  it('richtet Absätze und Überschriften gemeinsam aus und setzt zurück', () => {
    load('<h2>A</h2><p>b</p>');
    editor.chain().selectAll().setAlignment('center').run();
    expect(editorHtml(editor)).toBe('<h2 data-align="center">A</h2><p data-align="center">b</p>');
    editor.chain().selectAll().setAlignment(null).run();
    expect(editorHtml(editor)).toBe('<h2>A</h2><p>b</p>');
  });

  it('färbt Text und entfernt die Farbe wieder', () => {
    load('<p>Wort</p>');
    editor.chain().selectAll().setTextColor('accent').run();
    expect(editorHtml(editor)).toBe('<p><span data-color="accent">Wort</span></p>');
    editor.chain().selectAll().setTextColor(null).run();
    expect(editorHtml(editor)).toBe('<p>Wort</p>');
  });

  it('setzt, wechselt und entfernt Hinweisboxen', () => {
    load('<p>a</p>');
    editor.chain().setTextSelection(1).setCallout('info').run();
    expect(editorHtml(editor)).toBe('<div data-callout="info"><p>a</p></div>');
    editor.commands.setCallout('warning');
    expect(editorHtml(editor)).toBe('<div data-callout="warning"><p>a</p></div>');
    editor.commands.setCallout(null);
    expect(editorHtml(editor)).toBe('<p>a</p>');
  });

  it('entfernt nur die Hinweisbox, nicht die Liste darin', () => {
    load('<div data-callout="info"><p>a</p><ul><li><p>b</p></li></ul></div>');
    editor.chain().setTextSelection(7).run();
    expect(editor.isActive('bulletList')).toBe(true);
    editor.commands.setCallout(null);
    expect(editorHtml(editor)).toBe('<p>a</p><ul><li><p>b</p></li></ul>');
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
