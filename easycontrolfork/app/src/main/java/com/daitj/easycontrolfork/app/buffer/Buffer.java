package com.daitj.easycontrolfork.app.buffer;

import java.io.IOException;

public class Buffer {
  private final int capacity;
  private final byte[] buffer;
  private final Object lock = new Object();
  private int head = 0;
  private int tail = 0;
  private int count = 0;

  public Buffer(int capacity) {
    if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
    this.capacity = capacity;
    this.buffer = new byte[capacity];
  }

  public void write(byte[] data) {
    if (data == null || data.length == 0) return;
    synchronized (lock) {
      int offset = 0;
      int length = data.length;
      if (length >= capacity) {
        offset = length - capacity;
        length = capacity;
        head = 0;
        tail = 0;
        count = 0;
      } else {
        int overflow = count + length - capacity;
        if (overflow > 0) {
          head = (head + overflow) % capacity;
          count -= overflow;
        }
      }
      int first = Math.min(length, capacity - tail);
      System.arraycopy(data, offset, buffer, tail, first);
      System.arraycopy(data, offset + first, buffer, 0, length - first);
      tail = (tail + length) % capacity;
      count += length;
      lock.notifyAll();
    }
  }

  public byte[] read(int size) throws InterruptedException, IOException {
    if (size < 0 || size > capacity) throw new IOException("invalid read size");
    byte[] data = new byte[size];
    synchronized (lock) {
      while (count < size) lock.wait();
      int first = Math.min(size, capacity - head);
      System.arraycopy(buffer, head, data, 0, first);
      System.arraycopy(buffer, 0, data, first, size - first);
      head = (head + size) % capacity;
      count -= size;
    }
    return data;
  }

  public int getSize() {
    synchronized (lock) {
      return count;
    }
  }
}

