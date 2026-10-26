package com.daitj.easycontrolfork.app.buffer;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class BufferNew {
  private static final ByteBuffer CLOSE_MARKER = ByteBuffer.allocate(0);
  private static final String ERROR = "BufferNew error";

  private final AtomicBoolean closed = new AtomicBoolean(false);
  private final AtomicInteger size = new AtomicInteger(0);
  private final LinkedBlockingDeque<ByteBuffer> queue = new LinkedBlockingDeque<>();
  private final Object readLock = new Object();

  public void write(ByteBuffer data) {
    if (data == null || closed.get()) return;
    int length = data.remaining();
    if (length == 0) return;
    size.addAndGet(length);
    queue.offerLast(data);
  }

  public ByteBuffer read(int len) throws InterruptedException, IOException {
    if (len < 0) throw new IOException(ERROR);
    synchronized (readLock) {
      ensureOpen();
      ByteBuffer out = ByteBuffer.allocate(len);
      while (out.hasRemaining()) {
        ByteBuffer chunk = take();
        int count = Math.min(chunk.remaining(), out.remaining());
        int oldLimit = chunk.limit();
        chunk.limit(chunk.position() + count);
        out.put(chunk);
        chunk.limit(oldLimit);
        size.addAndGet(-count);
        if (chunk.hasRemaining()) queue.offerFirst(chunk);
      }
      out.flip();
      return out;
    }
  }

  public ByteBuffer readNext() throws InterruptedException, IOException {
    synchronized (readLock) {
      ensureOpen();
      ByteBuffer chunk = take();
      size.addAndGet(-chunk.remaining());
      return chunk;
    }
  }

  public ByteBuffer readByteArrayBeforeClose() {
    List<ByteBuffer> snapshot = new ArrayList<>(queue);
    int total = 0;
    for (ByteBuffer chunk : snapshot) if (chunk != CLOSE_MARKER) total += chunk.remaining();
    ByteBuffer out = ByteBuffer.allocate(total);
    for (ByteBuffer chunk : snapshot) if (chunk != CLOSE_MARKER) out.put(chunk.duplicate());
    out.flip();
    return out;
  }

  public boolean isEmpty() {
    return size.get() <= 0;
  }

  public int getSize() {
    return Math.max(size.get(), 0);
  }

  public void close() {
    if (!closed.compareAndSet(false, true)) return;
    queue.offerLast(CLOSE_MARKER);
  }

  private void ensureOpen() throws IOException {
    if (closed.get()) throw new IOException(ERROR);
  }

  private ByteBuffer take() throws InterruptedException, IOException {
    ByteBuffer chunk = queue.takeFirst();
    if (chunk == CLOSE_MARKER) {
      queue.offerFirst(chunk);
      throw new IOException(ERROR);
    }
    return chunk;
  }
}

