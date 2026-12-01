# 아이콘 전경(432px)을 4배(1728px)로 선명하게: 투명 테두리를 가까운 색으로 채워 vtracer로 벡터화하고 resvg로 그린 뒤,
# 원본 알파를 키워 가장자리만 또렷하게 합니다. 작은 검은 부분(눈·입 모양)은 원본을 키워 덮습니다.
# 사용: python gauge_icon_hires.py <in.png> <out_4x.png> 4   (pip: pillow numpy scipy vtracer resvg-py)
import sys, io, vtracer, resvg_py, numpy as np
from PIL import Image
from scipy import ndimage
src, out_png, K = sys.argv[1], sys.argv[2], int(sys.argv[3])
im = np.array(Image.open(src).convert('RGBA')).astype(np.float32)
rgb, a = im[..., :3], im[..., 3]
# 1) 투명한 곳을 가장 가까운 불투명 색으로 채워 테두리 번짐을 없앰
solid = a > 200
_, (iy, ix) = ndimage.distance_transform_edt(~solid, return_indices=True)
filled = rgb[iy, ix]
tmp_in = out_png + '.fill.png'
Image.fromarray(filled.astype(np.uint8)).resize((im.shape[1]*4, im.shape[0]*4), Image.LANCZOS).save(tmp_in)
svg_path = out_png + '.svg'
cfg = vtracer.Config()
for k, v in dict(hierarchical='stacked', mode='spline', filter_speckle=8, color_precision=7, layer_difference=8,
                 corner_threshold=60, length_threshold=4.0, max_iterations=10, splice_threshold=45, path_precision=3).items():
    setattr(cfg, k, v)
cfg.convert_file(tmp_in, svg_path)
W = im.shape[1] * K
col = np.array(Image.open(io.BytesIO(bytes(resvg_py.svg_to_bytes(svg_string=open(svg_path).read(), width=W, height=W)))).convert('RGBA')).astype(np.float32)[..., :3]
# 작은 검은 부분(눈·입 모양)은 트레이스가 뭉개므로 원본을 키운 뒤 대비를 높여 덮습니다
up = np.array(Image.fromarray(filled.astype(np.uint8)).resize((W, W), Image.BICUBIC)).astype(np.float32)
lum = up @ np.array([0.299, 0.587, 0.114], dtype=np.float32)
d = np.clip((110 - lum) / 50, 0, 1); d = d * d * (3 - 2 * d)
col = col * (1 - d[..., None]) + np.minimum(up, 40) * d[..., None]
# 2) 모양(알파)은 원본 알파를 키운 뒤 가장자리만 또렷하게
au = np.array(Image.fromarray(a.astype(np.uint8)).resize((W, W), Image.BICUBIC)).astype(np.float32) / 255
t = np.clip((au - 0.5) * 2.4 + 0.5, 0, 1)
t = t * t * (3 - 2 * t)
out = np.dstack([col, t * 255]).astype(np.uint8)
Image.fromarray(out).save(out_png)
print('ok', out.shape)
