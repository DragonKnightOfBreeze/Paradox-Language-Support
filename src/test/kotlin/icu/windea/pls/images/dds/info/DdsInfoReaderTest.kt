package icu.windea.pls.images.dds.info

import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test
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
class DdsInfoReaderTest {
    // region Binary Header Parsing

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

    // endregion

    // region Constants and Enum Lookups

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

    // endregion

    // region DdsPixelFormat Bitmask Matrix

    @Test
    fun d3dFormat_mapsMasksAndFourCc() {
        data class Case(
            val caseName: String,
            val flags: Int,
            val fourCC: Int,
            val bits: Int,
            val rMask: Int,
            val gMask: Int,
            val bMask: Int,
            val aMask: Int,
            val expected: D3dFormat,
        )

        val rgba = DdsConstants.DDS_RGBA
        val rgb = DdsConstants.DDPF_RGB
        val alpha = DdsConstants.DDPF_ALPHA
        val lum = DdsConstants.DDPF_LUMINANCE
        val fourcc = DdsConstants.DDPF_FOURCC

        val cases = listOf(
            Case("A1R5G5B5", rgba, 0, 16, 0x7c00, 0x3e0, 0x1f, 0x8000, D3dFormat.A1R5G5B5),
            Case("A4R4G4B4", rgba, 0, 16, 0xf00, 0xf0, 0xf, 0xf000, D3dFormat.A4R4G4B4),
            Case("A8R3G3B2", rgba, 0, 16, 0xe0, 0x1c, 0x3, 0xff00, D3dFormat.A8R3G3B2),
            Case("A8B8G8R8", rgba, 0, 32, 0xff, 0xff00, 0xff0000, -0x1000000, D3dFormat.A8B8G8R8),
            Case("G16R16", rgba, 0, 32, 0xffff, -0x10000, 0, 0, D3dFormat.G16R16),
            Case("A2B10G10R10", rgba, 0, 32, 0x3ff, 0xffc00, 0x3ff00000, 0, D3dFormat.A2B10G10R10),
            Case("A8R8G8B8", rgba, 0, 32, 0xff0000, 0xff00, 0xff, -0x1000000, D3dFormat.A8R8G8B8),
            Case("A2R10G10B10", rgba, 0, 32, 0x3ff00000, 0xffc00, 0x3ff, -0x40000000, D3dFormat.A2R10G10B10),
            Case("R5G6B5", rgb, 0, 16, 0xf800, 0x7e0, 0x1f, 0, D3dFormat.R5G6B5),
            Case("X1R5G5B5", rgb, 0, 16, 0x7c00, 0x3e0, 0x1f, 0, D3dFormat.X1R5G5B5),
            Case("X4R4G4B4", rgb, 0, 16, 0xf00, 0xf0, 0xf, 0, D3dFormat.X4R4G4B4),
            Case("R8G8B8", rgb, 0, 24, 0xff0000, 0xff00, 0xff, 0, D3dFormat.R8G8B8),
            Case("X8R8G8B8", rgb, 0, 32, 0xff0000, 0xff00, 0xff, 0, D3dFormat.X8R8G8B8),
            Case("X8B8G8R8", rgb, 0, 32, 0xff, 0xff00, 0xff0000, 0, D3dFormat.X8B8G8R8),
            Case("A8", alpha, 0, 8, 0, 0, 0, 0xff, D3dFormat.A8),
            Case("A4L4", lum, 0, 8, 0xf, 0, 0, 0xf0, D3dFormat.A4L4),
            Case("L8", lum, 0, 8, 0xff, 0, 0, 0, D3dFormat.L8),
            Case("A8L8", lum, 0, 16, 0xff, 0, 0, 0xff00, D3dFormat.A8L8),
            Case("L16", lum, 0, 16, 0xffff, 0, 0, 0, D3dFormat.L16),
            Case("DXT1", fourcc, DdsConstants.make4CC("DXT1"), 0, 0, 0, 0, 0, D3dFormat.DXT1),
            Case("UNKNOWN (fourCC=ZZZZ)", fourcc, DdsConstants.make4CC("ZZZZ"), 0, 0, 0, 0, 0, D3dFormat.UNKNOWN),
            Case("UNKNOWN (flags=0)", 0, 0, 32, 0, 0, 0, 0, D3dFormat.UNKNOWN),
        )

        collectMatrixFailures("DdsPixelFormat bitmask matrix") {
            for (case in cases) {
                runCase(case.caseName) {
                    val pf = DdsPixelFormat(32, case.flags, case.fourCC, case.bits, case.rMask, case.gMask, case.bMask, case.aMask)
                    Assert.assertEquals(case.expected, pf.d3dFormat())
                }
            }
        }
    }

    // endregion
}
