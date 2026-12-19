package cn.captainleo.pad;

import java.io.*;
import java.util.*;
import java.util.zip.CRC32;

/** Private snapshot. Bump FORMAT when the matching rules or serialized fields change. */
final class IndexFile {
  private static final int FORMAT = 0x434c0002;
  private static final int MAX_ENTRIES = 20000;
  private static final int MAX_BYTES = 8 * 1024 * 1024;

  static final long CHECK_INTERVAL = 30 * 60_000L;
  final List<Apps> apps;
  final int boot, sequence;
  final long checkedAt;

  IndexFile(List<Apps> apps, int boot, int sequence, long checkedAt) {
    this.apps = apps;
    this.boot = boot;
    this.sequence = sequence;
    this.checkedAt = checkedAt;
  }

  boolean canCheckChanges(int currentBoot, long now) {
    return boot >= 0
        && currentBoot == boot
        && sequence >= 0
        && now >= checkedAt
        && now - checkedAt < CHECK_INTERVAL;
  }

  void write(OutputStream stream, String locale) throws IOException {
    if (apps.size() > MAX_ENTRIES) throw new IOException("Too many launcher entries");
    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    DataOutputStream data = new DataOutputStream(buffer);
    data.writeInt(FORMAT);
    data.writeUTF(locale);
    data.writeInt(boot);
    data.writeInt(sequence);
    data.writeLong(checkedAt);
    data.writeInt(apps.size());
    for (Apps app : apps) {
      data.writeUTF(app.id);
      data.writeUTF(app.label);
      Match m = app.match;
      int n = m.digits.length();
      if (n > 65535) throw new IOException("Index label too long");
      data.writeShort(n);
      for (int i = 0; i < n; i++) {
        int digit = m.digits.charAt(i) - '0';
        data.writeByte(digit | (m.boundary[i] ? 16 : 0) | (m.literal[i] ? 32 : 0));
      }
      if (buffer.size() > MAX_BYTES) throw new IOException("Index too large");
    }
    byte[] content = buffer.toByteArray();
    CRC32 crc = new CRC32();
    crc.update(content);
    DataOutputStream out = new DataOutputStream(stream);
    out.writeInt(content.length);
    out.writeInt((int) crc.getValue());
    out.write(content);
    out.flush();
  }

  static IndexFile read(InputStream stream, String locale) throws IOException {
    DataInputStream in = new DataInputStream(stream);
    int size = in.readInt(), checksum = in.readInt();
    if (size < 0 || size > MAX_BYTES) throw new IOException("Bad index length");
    byte[] content = new byte[size];
    in.readFully(content);
    CRC32 crc = new CRC32();
    crc.update(content);
    if (checksum != (int) crc.getValue() || in.read() != -1) throw new IOException("Damaged index");
    DataInputStream data = new DataInputStream(new ByteArrayInputStream(content));
    if (data.readInt() != FORMAT || !locale.equals(data.readUTF()))
      throw new IOException("Obsolete index");
    int boot = data.readInt(), sequence = data.readInt();
    long checkedAt = data.readLong();
    int count = data.readInt();
    if (count < 0 || count > MAX_ENTRIES) throw new IOException("Bad index count");
    List<Apps> apps = new ArrayList<>(count);
    for (int j = 0; j < count; j++) {
      String id = data.readUTF(), label = data.readUTF();
      if (id.indexOf('/') < 1 || id.endsWith("/")) throw new IOException("Invalid component");
      int n = data.readUnsignedShort();
      char[] digits = new char[n];
      boolean[] boundary = new boolean[n], literal = new boolean[n];
      for (int i = 0; i < n; i++) {
        int code = data.readUnsignedByte();
        if ((code & 15) > 9 || code >= 64) throw new IOException("Invalid match code");
        digits[i] = (char) ('0' + (code & 15));
        boundary[i] = (code & 16) != 0;
        literal[i] = (code & 32) != 0;
      }
      apps.add(new Apps(id, label, new Match(new String(digits), boundary, literal)));
    }
    if (data.read() != -1) throw new IOException("Unexpected trailing data");
    return new IndexFile(Collections.unmodifiableList(apps), boot, sequence, checkedAt);
  }
}
