from PIL import Image, ImageDraw
import os


def make(path: str, c1, c2, mark, dot):
    s = 432
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    for y in range(s):
        t = y / (s - 1)
        col = tuple(int(c1[i] * (1 - t) + c2[i] * t) for i in range(3)) + (255,)
        draw.line([(0, y), (s, y)], fill=col)
    mask = Image.new("L", (s, s), 0)
    ImageDraw.Draw(mask).rounded_rectangle([24, 24, s - 24, s - 24], radius=104, fill=255)
    img.putalpha(mask)
    draw = ImageDraw.Draw(img)
    w = 34
    draw.line([(132, 126), (300, 306)], fill=mark, width=w)
    draw.line([(300, 126), (132, 306)], fill=mark, width=w)
    for x, y in [(132, 126), (300, 306), (300, 126), (132, 306)]:
        draw.ellipse([x - w // 2, y - w // 2, x + w // 2, y + w // 2], fill=mark)
    draw.ellipse([306, 76, 356, 126], fill=dot)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
make(os.path.join(ROOT, "app-client", "src", "main", "res", "drawable", "ic_launcher_client.png"), (255, 91, 53), (242, 181, 68), (255, 250, 244, 255), (29, 24, 21, 255))
make(os.path.join(ROOT, "app-merchant", "src", "main", "res", "drawable", "ic_launcher_merchant.png"), (12, 20, 34), (30, 58, 46), (200, 243, 106, 255), (101, 220, 200, 255))
print("icons generated")
