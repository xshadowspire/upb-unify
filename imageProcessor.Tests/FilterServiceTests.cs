using ImageProcessor.Services;
using SixLabors.ImageSharp;
using SixLabors.ImageSharp.PixelFormats;
using Xunit;

namespace ImageProcessor.Tests;

public class FilterServiceTests
{
    private readonly FilterService _service = new();

    [Fact]
    public async Task Jpeg_is_filtered_and_stays_jpeg()
    {
        var (data, mimeType) = await _service.ProcessImageAsync(Encode((image, s) => image.SaveAsJpeg(s)), "Sepia");

        Assert.Equal("image/jpeg", mimeType);
        Assert.NotEmpty(data);
    }

    // Decodorul TIFF din ImageSharp 3.1.x are vulnerabilități cunoscute: serviciul nu trebuie să ajungă la el.
    [Fact]
    public async Task Tiff_is_rejected_before_decoding()
    {
        await Assert.ThrowsAsync<UnknownImageFormatException>(
            () => _service.ProcessImageAsync(Encode((image, s) => image.SaveAsTiff(s)), "Sepia"));
    }

    private static MemoryStream Encode(Action<Image, Stream> save)
    {
        using var image = new Image<Rgba32>(16, 16);
        var stream = new MemoryStream();
        save(image, stream);
        stream.Position = 0;
        return stream;
    }
}
