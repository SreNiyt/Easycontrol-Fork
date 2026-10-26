package com.daitj.easycontrolfork.app.buffer;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

public class BufferStream {
  private final AtomicBoolean closed = new AtomicBoolean(false);
  private volatile boolean canWrite;
  private final boolean canMultipleSend;

  private final BufferNew source = new BufferNew();
  private final BufferNew sink = new BufferNew();
  private final UnderlySocketFunction underlySocketFunction;

  public BufferStream(boolean canWrite, boolean canMultipleSend, UnderlySocketFunction underlySocketFunction) throws Exception {
    this.canWrite = canWrite;
    this.canMultipleSend = canMultipleSend;
    this.underlySocketFunction = underlySocketFunction;
    underlySocketFunction.connect(this);
  }

  public BufferStream(boolean canWrite, UnderlySocketFunction underlySocketFunction) throws Exception {
    this(canWrite, true, underlySocketFunction);
  }

  public BufferStream(UnderlySocketFunction underlySocketFunction) throws Exception {
    this(true, true, underlySocketFunction);
  }

  public void pushSource(ByteBuffer byteBuffer) {
    if (byteBuffer != null) source.write(byteBuffer);
  }

  public byte readByte() throws InterruptedException, IOException {
    return readByteArray(1).get();
  }

  public short readShort() throws InterruptedException, IOException {
    return readByteArray(2).getShort();
  }

  public int readInt() throws InterruptedException, IOException {
    return readByteArray(4).getInt();
  }

  public long readLong() throws InterruptedException, IOException {
    return readByteArray(8).getLong();
  }

  public ByteBuffer readAllBytes() throws InterruptedException, IOException {
    return readByteArray(getSize());
  }

  public ByteBuffer readByteArray(int size) throws InterruptedException, IOException {
    ensureOpen();
    return source.read(size);
  }

  public ByteBuffer readByteArrayBeforeClose() {
    return source.readByteArrayBeforeClose();
  }

  public void write(ByteBuffer byteBuffer) throws Exception {
    ensureOpen();
    sink.write(byteBuffer);
    pollSink();
  }

  public void setCanWrite(boolean canWrite) throws Exception {
    if (closed.get()) return;
    this.canWrite = canWrite;
    if (canWrite) pollSink();
  }

  public boolean isEmpty() {
    return source.isEmpty();
  }

  public int getSize() {
    return source.getSize();
  }

  public boolean isClosed() {
    return closed.get();
  }

  public void flush() throws Exception {
    underlySocketFunction.flush(this);
  }

  public void close() {
    if (!closed.compareAndSet(false, true)) return;
    source.close();
    sink.close();
    try {
      underlySocketFunction.close(this);
    } catch (Exception ignored) {
    }
  }

  private void ensureOpen() throws IOException {
    if (closed.get()) throw new IOException("connection is closed");
  }

  private synchronized void pollSink() throws Exception {
    if (closed.get() || !canWrite || sink.isEmpty()) return;
    ByteBuffer data = canMultipleSend ? sink.read(sink.getSize()) : sink.readNext();
    underlySocketFunction.write(this, data);
  }

  public interface UnderlySocketFunction {
    void connect(BufferStream bufferStream) throws Exception;

    void write(BufferStream bufferStream, ByteBuffer buffer) throws Exception;

    void flush(BufferStream bufferStream) throws Exception;

    void close(BufferStream bufferStream) throws Exception;
  }
}

