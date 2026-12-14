export async function readLimitedBody(response, maxBytes) {
  if (!response || !Number.isSafeInteger(maxBytes) || maxBytes < 0) {
    throw new TypeError('A response and a non-negative byte limit are required.');
  }

  const contentLength = response.headers?.get?.('content-length') || '';
  if (/^\\d+$/.test(contentLength) && Number(contentLength) > maxBytes) {
    try { await response.body?.cancel(); } catch (_) {}
    throw new Error('Response body exceeds ' + maxBytes + ' bytes limit.');
  }

  if (!response.body || typeof response.body.getReader !== 'function') {
    const text = await response.text();
    if (Buffer.byteLength(text, 'utf8') > maxBytes) {
      throw new Error('Response body exceeds ' + maxBytes + ' bytes limit.');
    }
    return text;
  }

  const reader = response.body.getReader();
  const chunks = [];
  let totalBytes = 0;
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      const chunk = Buffer.from(value);
      totalBytes += chunk.length;
      if (totalBytes > maxBytes) {
        try { await reader.cancel(); } catch (_) {}
        throw new Error('Response body exceeds ' + maxBytes + ' bytes limit.');
      }
      chunks.push(chunk);
    }
    return Buffer.concat(chunks, totalBytes).toString('utf8');
  } finally {
    try { reader.releaseLock(); } catch (_) {}
  }
}
