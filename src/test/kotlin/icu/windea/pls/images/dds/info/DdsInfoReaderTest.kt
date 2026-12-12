package icu.windea.pls.images.dds.info

import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException

/**
 * @see DdsInfoReader
 * @see DdsPixelFormat
 * @see DdsConstants
 * @see D3dFormat
 * @see DxgiFormat
 * @see D3d10ResourceDimension
 */
@RunWith(Enclosed::class)
class DdsInfoReaderTest {
    // region Binary Header Parsing

    @RunWith(JUnit4::class)
    class ReaderTests {
        private fun ByteArrayOutputStream.writeIntLE(value: Int) {
            write(value and 0xFF)
            write((value ushr 8) and 0xFF)
            write((value ushr 16) and 0xFF)
            write((value ushr 24) and 0xFF)
        }

        private fun buildDdsBytes(
            magic: Int = DdsConstants.DDS_MAGIC,
            headerSize: Int = DdsConstants.HEADER_SIZE,
            height: Int = 64,
            width: Int = 128,
            pixelFormatSize: Int = DdsConstants.PIXEL_FORMAT_SIZE,
            pfFlags: Int = DdsConstants.DDPF_FOURCC,
            pfFourCC: Int = DdsConstants.make4CC("DXT5"),
            rgbBits: Int = 0,
            rMask: Int = 0,
            gMask: Int = 0,
            bMask: Int = 0,
            aMask: Int = 0,
            dxt10Dxgi: Int? = null,
            dxt10Dim: Int = D3d10ResourceDimension.TEXTURE2D.value,
            dxt10ArraySize: Int = 1,
        ): ByteArray {
            val out = ByteArrayOutputStream()
            out.writeIntLE(magic)
            out.writeIntLE(headerSize)
            out.writeIntLE(0x1007) // dwFlags
            out.writeIntLE(height)
            out.writeIntLE(width)
            out.writeIntLE(0) // dwPitchOrLinearSize
            out.writeIntLE(0) // dwDepth
            out.writeIntLE(1) // dwMipMapCount
            repeat(11) { out.writeIntLE(0) } // dwReserved1
            out.writeIntLE(pixelFormatSize)
            out.writeIntLE(pfFlags)
            out.writeIntLE(pfFourCC)
            out.writeIntLE(rgbBits)
            out.writeIntLE(rMask)
            out.writeIntLE(gMask)
            out.writeIntLE(bMask)
            out.writeIntLE(aMask)
            repeat(5) { out.writeIntLE(0) } // dwCaps..dwReserved2
            if (dxt10Dxgi != null) {
                out.writeIntLE(dxt10Dxgi)
                out.writeIntLE(dxt10Dim)
                out.writeIntLE(0) // miscFlag
                out.writeIntLE(dxt10ArraySize)
                out.writeIntLE(0) // miscFlags2
            }
            return out.toByteArray()
        }

        @Test
        fun read_validLegacyDxt5Header_returnsD3dFormat() {
            val bytes = buildDdsBytes(height = 256, width = 512, pfFlags = DdsConstants.DDPF_FOURCC, pfFourCC = DdsConstants.make4CC("DXT5"))
            val info = DdsInfoReader.read(ByteArrayInputStream(bytes))
            Assert.assertEquals(512, info.width)
            Assert.assertEquals(256, info.height)
            Assert.assertEquals("DXT5", info.d3dFormat)
            Assert.assertNull(info.dxgiFormat)
            Assert.assertNull(info.header10)
            Assert.assertEquals("D3DFMT_DXT5", info.format)
        }

        @Test
        fun read_validDxt10ExtendedHeader_returnsDxgiFormat() {
            val bytes = buildDdsBytes(
                height = 32,
                width = 64,
                pfFlags = DdsConstants.DDPF_FOURCC,
                pfFourCC = DdsConstants.DDS_DX10,
                dxt10Dxgi = DxgiFormat.BC7_UNORM.value,
                dxt10Dim = D3d10ResourceDimension.TEXTURE2D.value,
                dxt10ArraySize = 1,
            )
            val info = DdsInfoReader.read(ByteArrayInputStream(bytes))
            Assert.assertEquals(64, info.width)
            Assert.assertEquals(32, info.height)
            Assert.assertNotNull(info.header10)
            Assert.assertEquals("BC7_UNORM", info.dxgiFormat)
            Assert.assertEquals("DXGI_FORMAT_BC7_UNORM", info.format)
        }

        @Test
        fun read_rejectsInvalidMagicHeaderSizePixelFormatSizeAndArraySize() {
            Assert.assertThrows(IllegalArgumentException::class.java) {
                DdsInfoReader.read(ByteArrayInputStream(buildDdsBytes(magic = 0x12345678)))
            }
            Assert.assertThrows(IllegalArgumentException::class.java) {
                DdsInfoReader.read(ByteArrayInputStream(buildDdsBytes(headerSize = 100)))
            }
            Assert.assertThrows(IllegalArgumentException::class.java) {
                DdsInfoReader.read(ByteArrayInputStream(buildDdsBytes(pixelFormatSize = 16)))
            }
            Assert.assertThrows(IllegalArgumentException::class.java) {
                DdsInfoReader.read(
                    ByteArrayInputStream(
                        buildDdsBytes(
                            pfFlags = DdsConstants.DDPF_FOURCC,
                            pfFourCC = DdsConstants.DDS_DX10,
                            dxt10Dxgi = DxgiFormat.BC7_UNORM.value,
                            dxt10ArraySize = 0,
                        ),
                    ),
                )
            }
        }

        @Test
        fun read_truncatedStreamThrowsEofException() {
            val full = buildDdsBytes()
            val truncated = full.copyOf(20)
            Assert.assertThrows(EOFException::class.java) {
                DdsInfoReader.read(ByteArrayInputStream(truncated))
            }
        }
    }

    // endregion

    // region Constants and Enum Lookups

    @RunWith(JUnit4::class)
    class ConstantsAndEnumTests {
        @Test
        fun make4ccAndGetStringFrom4cc_roundTripAndValidateLength() {
            val code = DdsConstants.make4CC("DX10")
            Assert.assertEquals("DX10", DdsConstants.getStringFrom4CC(code))
            Assert.assertThrows(IllegalArgumentException::class.java) {
                DdsConstants.make4CC("ABC")
            }
        }

        @Test
        fun formatAndDimensionEnums_resolveKnownAndRejectUnknown() {
            Assert.assertEquals(D3dFormat.DXT1, D3dFormat.get(DdsConstants.make4CC("DXT1")))
            Assert.assertThrows(NoSuchElementException::class.java) { D3dFormat.get(-999) }

            Assert.assertEquals(DxgiFormat.R8G8B8A8_UNORM, DxgiFormat.get(28))
            Assert.assertThrows(NoSuchElementException::class.java) { DxgiFormat.get(-999) }

            Assert.assertEquals(D3d10ResourceDimension.TEXTURE2D, D3d10ResourceDimension.get(3))
            Assert.assertThrows(NoSuchElementException::class.java) { D3d10ResourceDimension.get(-999) }
        }
    }

    // endregion

    // region DdsPixelFormat Bitmask Matrix

    @RunWith(Parameterized::class)
    class PixelFormatMatrixTests(
        private val flags: Int,
        private val fourCC: Int,
        private val bits: Int,
        private val rMask: Int,
        private val gMask: Int,
        private val bMask: Int,
        private val aMask: Int,
        private val expected: D3dFormat,
    ) {
        @Test
        fun d3dFormat_mapsMasksAndFourCc() {
            val pf = DdsPixelFormat(32, flags, fourCC, bits, rMask, gMask, bMask, aMask)
            Assert.assertEquals(expected, pf.d3dFormat())
        }

        companion object {
            private val rgba = DdsConstants.DDS_RGBA
            private val rgb = DdsConstants.DDPF_RGB
            private val alpha = DdsConstants.DDPF_ALPHA
            private val lum = DdsConstants.DDPF_LUMINANCE
            private val fourcc = DdsConstants.DDPF_FOURCC

            @JvmStatic
            @Parameterized.Parameters(name = "{7}")
            fun data(): Collection<Array<Any>> = listOf(
                arrayOf(rgba, 0, 16, 0x7c00, 0x3e0, 0x1f, 0x8000, D3dFormat.A1R5G5B5),
                arrayOf(rgba, 0, 16, 0xf00, 0xf0, 0xf, 0xf000, D3dFormat.A4R4G4B4),
                arrayOf(rgba, 0, 16, 0xe0, 0x1c, 0x3, 0xff00, D3dFormat.A8R3G3B2),
                arrayOf(rgba, 0, 32, 0xff, 0xff00, 0xff0000, -0x1000000, D3dFormat.A8B8G8R8),
                arrayOf(rgba, 0, 32, 0xffff, -0x10000, 0, 0, D3dFormat.G16R16),
                arrayOf(rgba, 0, 32, 0x3ff, 0xffc00, 0x3ff00000, 0, D3dFormat.A2B10G10R10),
                arrayOf(rgba, 0, 32, 0xff0000, 0xff00, 0xff, -0x1000000, D3dFormat.A8R8G8B8),
                arrayOf(rgba, 0, 32, 0x3ff00000, 0xffc00, 0x3ff, -0x40000000, D3dFormat.A2R10G10B10),
                arrayOf(rgb, 0, 16, 0xf800, 0x7e0, 0x1f, 0, D3dFormat.R5G6B5),
                arrayOf(rgb, 0, 16, 0x7c00, 0x3e0, 0x1f, 0, D3dFormat.X1R5G5B5),
                arrayOf(rgb, 0, 16, 0xf00, 0xf0, 0xf, 0, D3dFormat.X4R4G4B4),
                arrayOf(rgb, 0, 24, 0xff0000, 0xff00, 0xff, 0, D3dFormat.R8G8B8),
                arrayOf(rgb, 0, 32, 0xff0000, 0xff00, 0xff, 0, D3dFormat.X8R8G8B8),
                arrayOf(rgb, 0, 32, 0xff, 0xff00, 0xff0000, 0, D3dFormat.X8B8G8R8),
                arrayOf(alpha, 0, 8, 0, 0, 0, 0xff, D3dFormat.A8),
                arrayOf(lum, 0, 8, 0xf, 0, 0, 0xf0, D3dFormat.A4L4),
                arrayOf(lum, 0, 8, 0xff, 0, 0, 0, D3dFormat.L8),
                arrayOf(lum, 0, 16, 0xff, 0, 0, 0xff00, D3dFormat.A8L8),
                arrayOf(lum, 0, 16, 0xffff, 0, 0, 0, D3dFormat.L16),
                arrayOf(fourcc, DdsConstants.make4CC("DXT1"), 0, 0, 0, 0, 0, D3dFormat.DXT1),
                arrayOf(fourcc, DdsConstants.make4CC("ZZZZ"), 0, 0, 0, 0, 0, D3dFormat.UNKNOWN),
                arrayOf(0, 0, 32, 0, 0, 0, 0, D3dFormat.UNKNOWN),
            )
        }
    }

    // endregion
}
