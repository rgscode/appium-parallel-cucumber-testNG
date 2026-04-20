package mobile.runtime.apk;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads metadata from Android APK files, including package name, version name,
 * and version code from the AndroidManifest.xml. It also attempts to infer
 * metadata from the file path and name if the manifest is unavailable.
 */
public class ApkMetadataReader {
    private static final Pattern FILE_VERSION = Pattern.compile("(?i)(?:^|[_\\s-])v([0-9][A-Za-z0-9._-]*)");
    private static final Pattern CODE_IN_PARENTHESES = Pattern.compile("\\((\\d+)\\)");
    private static final Pattern VERSION_FOLDER = Pattern.compile("(?i)^v?([0-9][A-Za-z0-9._-]*)$");

    /**
     * Reads metadata from the specified APK file.
     *
     * @param apk the path to the APK file
     * @return an ApkArtifact containing the extracted metadata
     */
    public ApkArtifact read(Path apk) {
        ManifestMetadata manifest = readManifest(apk).orElse(ManifestMetadata.empty());
        String versionName = firstNonBlank(manifest.versionName(), versionNameFromPath(apk));
        Long versionCode = manifest.versionCode() == null ? versionCodeFromFileName(apk) : manifest.versionCode();
        String groupKey = manifest.packageName().isBlank() ? groupFromFileName(apk) : manifest.packageName();
        return new ApkArtifact(apk, manifest.packageName(), groupKey, versionName, versionCode);
    }

    /**
     * Attempts to read the AndroidManifest.xml from the APK zip file and parse its metadata.
     *
     * @param apk the path to the APK file
     * @return an Optional containing the manifest metadata, or empty if it could not be read
     */
    private Optional<ManifestMetadata> readManifest(Path apk) {
        try (ZipFile zipFile = new ZipFile(apk.toFile())) {
            ZipEntry manifest = zipFile.getEntry("AndroidManifest.xml");
            if (manifest == null) {
                return Optional.empty();
            }
            byte[] content = zipFile.getInputStream(manifest).readAllBytes();
            return Optional.of(new BinaryXmlManifestParser(content).parse());
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    /**
     * Infers the version name from the file path, looking at parent folder names
     * or version patterns in the file name itself.
     *
     * @param apk the path to the APK file
     * @return the inferred version name, or an empty string if not found
     */
    private String versionNameFromPath(Path apk) {
        Path parent = apk.getParent();
        if (parent != null) {
            Matcher folder = VERSION_FOLDER.matcher(parent.getFileName().toString());
            if (folder.matches()) {
                return folder.group(1);
            }
        }

        Matcher file = FILE_VERSION.matcher(apk.getFileName().toString());
        if (file.find()) {
            return file.group(1);
        }
        return "";
    }

    /**
     * Infers the version code from the file name, looking for a numeric value in parentheses.
     *
     * @param apk the path to the APK file
     * @return the inferred version code, or null if not found
     */
    private Long versionCodeFromFileName(Path apk) {
        Matcher matcher = CODE_IN_PARENTHESES.matcher(apk.getFileName().toString());
        if (!matcher.find()) {
            return null;
        }
        try {
            return Long.parseLong(matcher.group(1));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * Infers a group key (usually the application name) from the file name.
     *
     * @param apk the path to the APK file
     * @return the inferred group key
     */
    private String groupFromFileName(Path apk) {
        String fileName = apk.getFileName().toString();
        int apkIndex = fileName.toLowerCase(Locale.ROOT).lastIndexOf(".apk");
        String stem = apkIndex >= 0 ? fileName.substring(0, apkIndex) : fileName;
        return stem.replaceAll("(?i)[_\\s-]*v\\d.*$", "").trim();
    }

    private String firstNonBlank(String first, String second) {
        return first == null || first.isBlank() ? second : first;
    }

    /**
     * Internal representation of metadata extracted from AndroidManifest.xml.
     */
    private record ManifestMetadata(String packageName, String versionName, Long versionCode) {
        static ManifestMetadata empty() {
            return new ManifestMetadata("", "", null);
        }
    }

    /**
     * A parser for the binary XML format used by Android's AndroidManifest.xml.
     */
    private static class BinaryXmlManifestParser {
        private static final int RES_XML_TYPE = 0x0003;
        private static final int RES_STRING_POOL_TYPE = 0x0001;
        private static final int RES_XML_START_ELEMENT_TYPE = 0x0102;
        private static final int TYPE_STRING = 0x03;
        private static final int TYPE_INT_DEC = 0x10;
        private static final int TYPE_INT_HEX = 0x11;
        private static final int NO_INDEX = -1;
        private static final int UTF8_FLAG = 0x00000100;

        private final ByteBuffer buffer;
        private StringPool stringPool;

        /**
         * Constructs a parser for the given binary XML content.
         *
         * @param content the binary XML content as a byte array
         */
        BinaryXmlManifestParser(byte[] content) {
            this.buffer = ByteBuffer.wrap(content).order(ByteOrder.LITTLE_ENDIAN);
        }

        /**
         * Parses the binary XML and extracts manifest metadata.
         *
         * @return the extracted ManifestMetadata
         * @throws IOException if a parsing error occurs
         */
        ManifestMetadata parse() throws IOException {
            int offset = 0;
            if (typeAt(0) == RES_XML_TYPE) {
                offset = headerSizeAt(0);
            }

            while (offset + 8 <= buffer.capacity()) {
                int type = typeAt(offset);
                int size = sizeAt(offset);
                if (size <= 0 || offset + size > buffer.capacity()) {
                    break;
                }

                if (type == RES_STRING_POOL_TYPE) {
                    stringPool = StringPool.read(buffer, offset);
                } else if (type == RES_XML_START_ELEMENT_TYPE && stringPool != null) {
                    ManifestMetadata metadata = parseStartElement(offset);
                    if (metadata != null) {
                        return metadata;
                    }
                }
                offset += size;
            }
            return ManifestMetadata.empty();
        }

        /**
         * Parses a START_ELEMENT node in the binary XML.
         *
         * @param offset the offset of the node in the buffer
         * @return the extracted metadata if the element is 'manifest', null otherwise
         * @throws IOException if a parsing error occurs
         */
        private ManifestMetadata parseStartElement(int offset) throws IOException {
            int nodeOffset = offset + 8;
            int attrExtOffset = nodeOffset + 8;
            int elementNameIndex = intAt(attrExtOffset + 4);
            String elementName = stringPool.get(elementNameIndex);
            if (!"manifest".equals(elementName)) {
                return null;
            }

            int attributeStart = ushortAt(attrExtOffset + 8);
            int attributeSize = ushortAt(attrExtOffset + 10);
            int attributeCount = ushortAt(attrExtOffset + 12);
            int attributesOffset = attrExtOffset + attributeStart;

            String packageName = "";
            String versionName = "";
            Long versionCode = null;

            for (int index = 0; index < attributeCount; index++) {
                int attributeOffset = attributesOffset + index * attributeSize;
                if (attributeOffset + 20 > buffer.capacity()) {
                    break;
                }

                String name = stringPool.get(intAt(attributeOffset + 4));
                String value = attributeValue(attributeOffset);
                if ("package".equals(name)) {
                    packageName = value;
                } else if ("versionName".equals(name)) {
                    versionName = value;
                } else if ("versionCode".equals(name)) {
                    versionCode = longValue(value);
                }
            }
            return new ManifestMetadata(packageName, versionName, versionCode);
        }

        /**
         * Extracts the value of an attribute at the specified offset.
         *
         * @param attributeOffset the offset of the attribute
         * @return the attribute value as a string
         * @throws IOException if a parsing error occurs
         */
        private String attributeValue(int attributeOffset) throws IOException {
            int rawValue = intAt(attributeOffset + 8);
            if (rawValue != NO_INDEX) {
                return stringPool.get(rawValue);
            }

            int dataType = Byte.toUnsignedInt(buffer.get(attributeOffset + 15));
            int data = intAt(attributeOffset + 16);
            if (dataType == TYPE_STRING) {
                return stringPool.get(data);
            }
            if (dataType == TYPE_INT_DEC || dataType == TYPE_INT_HEX) {
                return Integer.toUnsignedString(data);
            }
            return "";
        }

        private Long longValue(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        private int typeAt(int offset) {
            return ushortAt(offset);
        }

        private int headerSizeAt(int offset) {
            return ushortAt(offset + 2);
        }

        private int sizeAt(int offset) {
            return intAt(offset + 4);
        }

        private int ushortAt(int offset) {
            return Short.toUnsignedInt(buffer.getShort(offset));
        }

        private int intAt(int offset) {
            return buffer.getInt(offset);
        }

        /**
         * Represents a string pool in the binary XML.
         */
        private record StringPool(ByteBuffer buffer, int chunkOffset, int stringCount, int stringsStart, int[] offsets,
                                  boolean utf8) {

            /**
             * Reads a string pool from the buffer at the specified offset.
             *
             * @param buffer the buffer containing the binary XML
             * @param chunkOffset the offset of the string pool chunk
             * @return a StringPool object
             */
            static StringPool read(ByteBuffer buffer, int chunkOffset) {
                int headerSize = Short.toUnsignedInt(buffer.getShort(chunkOffset + 2));
                int stringCount = buffer.getInt(chunkOffset + 8);
                int flags = buffer.getInt(chunkOffset + 16);
                int stringsStart = buffer.getInt(chunkOffset + 20);
                int[] offsets = new int[stringCount];
                int offsetsStart = chunkOffset + headerSize;
                for (int index = 0; index < stringCount; index++) {
                    offsets[index] = buffer.getInt(offsetsStart + index * 4);
                }
                return new StringPool(
                        buffer,
                        chunkOffset,
                        stringCount,
                        stringsStart,
                        offsets,
                        (flags & UTF8_FLAG) != 0
                );
            }

            /**
             * Retrieves a string from the pool by its index.
             *
             * @param index the index of the string
             * @return the string at the given index
             * @throws IOException if the index is out of bounds or reading fails
             */
            String get(int index) throws IOException {
                if (index < 0 || index >= stringCount) {
                    return "";
                }

                int stringOffset = chunkOffset + stringsStart + offsets[index];
                if (utf8) {
                    return readUtf8(stringOffset);
                }
                return readUtf16(stringOffset);
            }

            private String readUtf8(int offset) throws IOException {
                int cursor = offset;
                cursor += varLength8(cursor).bytes();
                VarLength byteLength = varLength8(cursor);
                cursor += byteLength.bytes();
                if (cursor + byteLength.length() > buffer.capacity()) {
                    throw new IOException("Invalid UTF-8 string pool item");
                }

                byte[] bytes = new byte[byteLength.length()];
                ByteBuffer duplicate = buffer.duplicate();
                duplicate.position(cursor);
                duplicate.get(bytes);
                return new String(bytes, StandardCharsets.UTF_8);
            }

            private String readUtf16(int offset) throws IOException {
                VarLength charLength = varLength16(offset);
                int cursor = offset + charLength.bytes();
                int byteLength = charLength.length() * 2;
                if (cursor + byteLength > buffer.capacity()) {
                    throw new IOException("Invalid UTF-16 string pool item");
                }

                byte[] bytes = new byte[byteLength];
                ByteBuffer duplicate = buffer.duplicate();
                duplicate.position(cursor);
                duplicate.get(bytes);
                return new String(bytes, StandardCharsets.UTF_16LE);
            }

            private VarLength varLength8(int offset) {
                int first = Byte.toUnsignedInt(buffer.get(offset));
                if ((first & 0x80) == 0) {
                    return new VarLength(first, 1);
                }
                int second = Byte.toUnsignedInt(buffer.get(offset + 1));
                return new VarLength(((first & 0x7F) << 8) | second, 2);
            }

            private VarLength varLength16(int offset) {
                int first = Short.toUnsignedInt(buffer.getShort(offset));
                if ((first & 0x8000) == 0) {
                    return new VarLength(first, 2);
                }
                int second = Short.toUnsignedInt(buffer.getShort(offset + 2));
                return new VarLength(((first & 0x7FFF) << 16) | second, 4);
            }
        }

        private record VarLength(int length, int bytes) {
        }
    }
}
