import test from 'node:test';
import assert from 'node:assert/strict';
import { readLimitedBody } from '../http-body.js';

test('reads a streamed response and preserves split UTF-8 characters', async () => {
  const encoded = Buffer.from('বাংলা live search');
  const response = new Response(new ReadableStream({
    start(controller) {
      controller.enqueue(encoded.subarray(0, 4));
      controller.enqueue(encoded.subarray(4));
      controller.close();
    }
  }));
  assert.equal(await readLimitedBody(response, 100), 'বাংলা live search');
});

test('rejects a response whose declared content length exceeds the limit', async () => {
  const response = new Response('0123456789', {
    headers: { 'content-length': '10' }
  });
  await assert.rejects(readLimitedBody(response, 5), /exceeds 5 bytes limit/);
});

test('rejects a streamed body that exceeds the limit without content length', async () => {
  const response = new Response(new ReadableStream({
    start(controller) {
      controller.enqueue(Buffer.from('1234'));
      controller.enqueue(Buffer.from('5678'));
      controller.close();
    }
  }));
  await assert.rejects(readLimitedBody(response, 5), /exceeds 5 bytes limit/);
});

test('returns an empty string for a response with no body', async () => {
  const response = new Response(null);
  assert.equal(await readLimitedBody(response, 10), '');
});
