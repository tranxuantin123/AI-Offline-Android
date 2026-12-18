#!/usr/bin/env python3
"""A05.45 "Thư viện mẫu vẽ": ảnh mẫu 100x100 (SVG) cho các con vật, đồ vật hay dùng trong game 2D.

Tín (A05.44): "vẽ con chó" ra một khối đỏ và vài đường kẻ. Qwen trên điện thoại không xếp nổi hình cho ra con chó,
nên app có sẵn mẫu đẹp: yêu cầu trùng mẫu thì vẽ ngay từ mẫu (ghi rõ "từ mẫu"), có yêu cầu thêm thì AI sửa từ mẫu.

Chạy:  python3 tools/mau-ve/gen_mau.py [thư_mục_xem_thử]
Sinh:  app/src/main/java/com/example/aioffline/MauVeData.kt (đừng sửa tay tệp đó), và preview.html nếu có thư mục.

Vai màu trong SVG (mỗi kiểu, "look", cho một bộ màu; chữ màu trong yêu cầu đổi các vai theo "follow"):
  {A} màu chính   {S} bóng tối của màu chính   {H} chỗ sáng của màu chính
  {B} phần sáng riêng (mõm, bụng)   {C} phần đậm riêng (tai, đốm, bờm)   {D} hồng (má, trong tai)
  {K} viền mắt (mặc định = {A}; màu tối thì thành sáng để mắt còn thấy)
Chỗ <!--x--> là nơi gắn đồ thêm của từng kiểu (vòng cổ, nơ).
"""
import math, os, re, sys

O = '#0b1220'   # viền
W = '#ffffff'
PINK = '#f9a8d4'
HOT = '#f472b6'

# Họ màu: (sáng L, chính M, tối D, rất tối X), toàn màu trong bảng 32 màu của app.
FAMILIES = {
    'do':        ('#fca5a5', '#ef4444', '#b91c1c', '#7f1d1d'),
    'cam':       ('#fdba74', '#f97316', '#c2410c', '#78350f'),
    'vang':      ('#fef08a', '#facc15', '#f97316', '#c2410c'),
    'xanh_la':   ('#86efac', '#22c55e', '#15803d', '#14532d'),
    'xanh_troi': ('#a5f3fc', '#38bdf8', '#1d4ed8', '#1e3a8a'),
    'xanh_duong':('#38bdf8', '#1d4ed8', '#1e3a8a', '#0b1220'),
    'tim':       ('#f9a8d4', '#8b5cf6', '#1e3a8a', '#0b1220'),
    'hong':      ('#ffffff', '#f9a8d4', '#f472b6', '#b91c1c'),
    'nau':       ('#d6a77a', '#a16207', '#78350f', '#78350f'),
    'nau_nhat':  ('#fde68a', '#d6a77a', '#a16207', '#78350f'),
    'xam':       ('#e5e7eb', '#94a3b8', '#475569', '#1f2937'),
    'den':       ('#475569', '#1f2937', '#0b1220', '#1f2937'),
    'trang':     ('#ffffff', '#ffffff', '#e5e7eb', '#94a3b8'),
    'kem':       ('#ffffff', '#fde68a', '#d6a77a', '#a16207'),
    'bac':       ('#ffffff', '#e5e7eb', '#94a3b8', '#475569'),
}
# Chữ màu (có dấu, so trên chữ thường NFC); cụm dài trước. "kem", "bạc", "ghi" chỉ tính khi có "màu" trước
# ("cây kem" là kem ăn). Màu tối: viền mắt thành sáng.
COLOR_WORDS = [
    ('xanh lá cây', 'xanh_la'), ('xanh lá', 'xanh_la'), ('xanh lục', 'xanh_la'), ('xanh dương', 'xanh_duong'),
    ('xanh lam', 'xanh_duong'), ('xanh nước biển', 'xanh_duong'), ('xanh da trời', 'xanh_troi'), ('xanh biển', 'xanh_duong'),
    ('xanh nhạt', 'xanh_troi'), ('nâu nhạt', 'nau_nhat'), ('vàng nâu', 'nau_nhat'), ('vàng kim', 'vang'), ('vàng óng', 'vang'),
    ('màu da', 'kem'), ('màu kem', 'kem'), ('màu bạc', 'bac'), ('màu ghi', 'xam'), ('đen tuyền', 'den'), ('trắng tinh', 'trang'),
    ('đỏ', 'do'), ('cam', 'cam'), ('vàng', 'vang'), ('xanh', 'xanh_troi'), ('tím', 'tim'),
    ('hồng', 'hong'), ('nâu', 'nau'), ('xám', 'xam'), ('đen', 'den'), ('trắng', 'trang'),
    ('red', 'do'), ('orange', 'cam'), ('yellow', 'vang'), ('green', 'xanh_la'), ('blue', 'xanh_troi'), ('purple', 'tim'),
    ('pink', 'hong'), ('brown', 'nau'), ('gray', 'xam'), ('grey', 'xam'), ('black', 'den'), ('white', 'trang'),
    ('gold', 'vang'), ('golden', 'vang'), ('silver', 'bac'),
]
DARK = {'den', 'xanh_duong'}


def n(v):
    s = ('%.1f' % v)
    return s[:-2] if s.endswith('.0') else s


def E(tag, **kw):
    parts = []
    for k, v in kw.items():
        if v is None:
            continue
        if isinstance(v, float):
            v = n(v)
        parts.append('%s="%s"' % (k.rstrip('_').replace('_', '-'), v))
    return '<%s %s/>' % (tag, ' '.join(parts))


def stroke_kw(st, sw):
    return dict(stroke=st, stroke_width=(n(sw) if st else None))


def circle(cx, cy, r, fill, st=None, sw=3.5):
    return E('circle', cx=float(cx), cy=float(cy), r=float(r), fill=fill, **stroke_kw(st, sw))


def ellipse(cx, cy, rx, ry, fill, st=None, sw=3.5, rot=0):
    t = 'rotate(%s %s %s)' % (n(rot), n(cx), n(cy)) if rot else None
    return E('ellipse', cx=float(cx), cy=float(cy), rx=float(rx), ry=float(ry), transform=t, fill=fill, **stroke_kw(st, sw))


def path(d, fill='none', st=None, sw=3.5):
    return E('path', d=d, fill=fill, **stroke_kw(st, sw))


def poly(pts, fill, st=None, sw=3.5):
    return E('polygon', points=' '.join('%s,%s' % (n(x), n(y)) for x, y in pts), fill=fill, **stroke_kw(st, sw))


def line(x1, y1, x2, y2, st=O, sw=2):
    return E('line', x1=float(x1), y1=float(y1), x2=float(x2), y2=float(y2), stroke=st, stroke_width=n(sw))


def rect(x, y, w, h, fill, rx=None, st=None, sw=3.5, rot=None):
    t = 'rotate(%s %s %s)' % (n(rot[0]), n(rot[1]), n(rot[2])) if rot else None
    return E('rect', x=float(x), y=float(y), width=float(w), height=float(h), rx=(float(rx) if rx else None), transform=t, fill=fill,
             **stroke_kw(st, sw))


def note(t):
    return '<!-- %s -->' % t


def tube(d, color, w=5.0, ow=3.0):
    """A thick line with an outline (tails, stems)."""
    return path(d, 'none', O, w + 2 * ow) + '\n' + path(d, 'none', color, w)


def blob(circles, fill, ow=3.5):
    """Circles joined into one shape with one outline (clouds, manes, wool, leaves)."""
    out = [circle(x, y, r + ow / 2, O) for x, y, r in circles]
    out += [circle(x, y, r, fill) for x, y, r in circles]
    return '\n'.join(out)


def shade(cx, cy, rx, ry, a0, a1, k, fill):
    """Crescent of shadow along the lower right edge of an ellipse (angles in degrees, y down)."""
    p0 = (cx + rx * math.cos(math.radians(a0)), cy + ry * math.sin(math.radians(a0)))
    p1 = (cx + rx * math.cos(math.radians(a1)), cy + ry * math.sin(math.radians(a1)))
    return path('M%s %s A%s %s 0 0 1 %s %s A%s %s 0 0 0 %s %s Z' % (
        n(p0[0]), n(p0[1]), n(rx), n(ry), n(p1[0]), n(p1[1]), n(rx * k), n(ry * k), n(p0[0]), n(p0[1])), fill)


def mirror_d(d):
    """Mirror a path around x = 50 (absolute M L C Q Z only: the numbers are x, y pairs)."""
    out = []
    for cmd, nums in re.findall(r'([MLCQZ])([^MLCQZ]*)', d):
        vals = [float(v) for v in re.findall(r'-?\d+(?:\.\d+)?', nums)]
        out.append(cmd + ' '.join(n(100 - v) if i % 2 == 0 else n(v) for i, v in enumerate(vals)))
    return ' '.join(out)


def mirror_pts(pts):
    return [(100 - x, y) for x, y in pts]


T = []


def add(key, note_, words, parts, looks, follow=None, weak=False):
    svg = '<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">\n' + '\n'.join(p for p in parts if p) + '\n</svg>'
    T.append(dict(key=key, note=note_, words=words, svg=svg, looks=looks, follow=follow or {'A': 'M', 'S': 'D', 'H': 'L'},
                  weak=weak))


def look(fam=None, x='', **roles):
    """A look: a colour family for A/S/H (plus any role given), and an extra (accessory) put at <!--x-->."""
    d = {}
    if fam:
        L, M, D, X = FAMILIES[fam]
        d.update(A=M, S=D, H=L)
    d.update(roles)
    d.setdefault('D', PINK)
    if x:
        d['x'] = x
    return d


# ---------------------------------------------------------------- accessories
def collar(color):
    return note('vòng cổ') + '\n' + tube('M34 62.5 Q50 72.5 66 62.5', color, 3.6, 1.8) + '\n' + circle(50, 71.2, 3.4, '#facc15', O, 1.6)


def bow(cx, cy, color=HOT, s=1.0):
    return '\n'.join([note('nơ'),
                      poly([(cx, cy), (cx - 10 * s, cy - 6 * s), (cx - 9 * s, cy + 7 * s)], color, O, 2),
                      poly([(cx, cy), (cx + 10 * s, cy - 6 * s), (cx + 9 * s, cy + 7 * s)], color, O, 2),
                      circle(cx, cy, 3 * s, color, O, 2)])


def bowtie(color='#ef4444'):
    return bow(50, 69.5, color, 0.8)


# ---------------------------------------------------------------- chibi mammals (sitting, front)
HEAD = (50, 40, 30, 26)
BODY = (50, 76, 22, 17)


def eyes(y=44, dx=11.5, rx=4.8, ry=6.2, ring=True):
    out = [note('mắt')]
    for cx in (50 - dx, 50 + dx):
        if ring:
            out.append(ellipse(cx, y, rx + 1.8, ry + 1.8, '{K}'))
        out.append(ellipse(cx, y, rx, ry, O))
        out.append(circle(cx - 1.7, y - 2.6, 2.0, W))
        out.append(circle(cx + 1.5, y + 2.8, 0.9, W))
    return '\n'.join(out)


def cheeks(y=53, dx=21, color='{D}'):
    return note('má hồng') + '\n' + ellipse(50 - dx, y, 4.8, 3, color) + '\n' + ellipse(50 + dx, y, 4.8, 3, color)


def head(h=HEAD, fill='{A}'):
    cx, cy, rx, ry = h
    return '\n'.join([note('đầu'), ellipse(cx, cy, rx, ry, fill), shade(cx, cy, rx, ry, -8, 108, 1.2, '{S}'),
                      ellipse(cx - rx * 0.52, cy - ry * 0.6, 6, 3.4, '{H}', rot=-30), ellipse(cx, cy, rx, ry, 'none', O, 3.5)])


def body(b=BODY, belly=True, feet='{A}', feet_y=None):
    cx, cy, rx, ry = b
    fy = feet_y or (cy + ry - 2)
    out = [note('thân'), ellipse(cx, cy, rx, ry, '{A}')]
    if belly:
        out.append(ellipse(cx, cy + 3, rx * 0.5, ry * 0.6, '{B}'))
    out += [shade(cx, cy, rx, ry, -15, 100, 1.22, '{S}'), ellipse(cx, cy, rx, ry, 'none', O, 3.5), note('chân trước')]
    for fx in (cx - 9.5, cx + 9.5):
        out.append(ellipse(fx, fy, 7.2, 5, feet, O, 3))
        out.append(line(fx - 2, fy + 1.5, fx - 2, fy + 4, O, 1.5))
        out.append(line(fx + 2, fy + 1.5, fx + 2, fy + 4, O, 1.5))
    return '\n'.join(out)


def ears_pointy(inner='{D}', fill='{A}'):
    d = 'M20 34 L22.5 10 Q23.5 4.5 28.5 7.5 L47 20 Z'
    di = 'M25 28 L26.3 13.5 L39.5 21.5 Z'
    return '\n'.join([note('tai trái'), path(d, fill, O, 3.5), path(di, inner),
                      note('tai phải'), path(mirror_d(d), fill, O, 3.5), path(mirror_d(di), inner)])


def ears_round(r=10, inner='{B}', fill='{A}', y=19, dx=24):
    out = []
    for side, cx in (('trái', 50 - dx), ('phải', 50 + dx)):
        out += [note('tai ' + side), circle(cx, y, r, fill, O, 3.5), circle(cx + (1 if cx < 50 else -1), y + 1, r * 0.55, inner)]
    return '\n'.join(out)


def ears_floppy(fill='{C}'):
    d = 'M37 17 C26 12 15 18 12 31 C9 44 12 55 19 57.5 C25.5 59.5 28.5 52 28.5 44 C28.5 34 32 26 39 21.5 Z'
    return '\n'.join([note('tai trái (cụp)'), path(d, fill, O, 3.5), note('tai phải (cụp)'), path(mirror_d(d), fill, O, 3.5)])


def ears_side(r=8.5, inner='{B}', fill='{A}', y=43):
    out = []
    for side, cx in (('trái', 20), ('phải', 80)):
        out += [note('tai ' + side), circle(cx, y, r, fill, O, 3.5), circle(cx + (1 if cx < 50 else -1), y, r * 0.52, inner)]
    return '\n'.join(out)


def nose_dog(y=51.5):
    return '\n'.join([note('mõm'), ellipse(50, y + 4, 10.5, 7.5, '{B}'), note('mũi'),
                      path('M45.8 %s Q50 %s 54.2 %s Q53 %s 50 %s Q47 %s 45.8 %s Z' % (
                          n(y - 1.3), n(y - 3.5), n(y - 1.3), n(y + 2.9), n(y + 3.4), n(y + 2.9), n(y - 1.3)), O),
                      ellipse(48.4, y - 1.2, 1.5, 0.8, W), note('miệng'),
                      path('M50 %s L50 %s M45 %s Q47.5 %s 50 %s Q52.5 %s 55 %s' % (
                          n(y + 3.4), n(y + 5.7), n(y + 5.3), n(y + 8.7), n(y + 5.7), n(y + 8.7), n(y + 5.3)), 'none', O, 1.8)])


def nose_cat(y=52, whiskers=True):
    out = [note('mõm'), ellipse(46.6, y + 3.6, 4.6, 3.6, '{B}'), ellipse(53.4, y + 3.6, 4.6, 3.6, '{B}'), note('mũi'),
           path('M47.4 %s L52.6 %s L50 %s Z' % (n(y - 0.4), n(y - 0.4), n(y + 2.4)), HOT, O, 1.2), note('miệng'),
           path('M50 %s L50 %s M46.2 %s Q48.2 %s 50 %s Q51.8 %s 53.8 %s' % (
               n(y + 2.4), n(y + 3.8), n(y + 3.6), n(y + 6.4), n(y + 3.8), n(y + 6.4), n(y + 3.6)), 'none', O, 1.6)]
    if whiskers:
        out.append(note('ria'))
        for a, b in ((y + 1, y - 2), (y + 4.5, y + 6)):
            out.append(line(31, a, 14, b, O, 1.6))
            out.append(line(69, a, 86, b, O, 1.6))
    return '\n'.join(out)


def nose_bear(y=51.5):
    return '\n'.join([note('mõm'), ellipse(50, y + 3.5, 10, 7.5, '{B}'), note('mũi'), ellipse(50, y, 4.2, 3, O), ellipse(48.6, y - 0.9, 1.3, 0.7, W),
                      note('miệng'), path('M50 %s L50 %s M46 %s Q50 %s 54 %s' % (n(y + 3), n(y + 5.5), n(y + 5), n(y + 9), n(y + 5)), 'none', O, 1.8)])


def mammal(key, note_, words, looks, ears='pointy', face='cat', tail=None, pattern=None, follow=None, head_=HEAD, body_=BODY,
           feet='{A}', ears_behind=None, eyes_y=44, cheeks_on=True, extra_front=None, body_extra=None):
    parts = []
    if tail:
        parts += [note('đuôi'), tail]
    behind = ears_behind if ears_behind is not None else (ears in ('pointy', 'round', 'side', 'custom_behind'))
    ear_svg = {'pointy': ears_pointy(), 'round': ears_round(), 'floppy': ears_floppy(), 'side': ears_side()}.get(ears, ears)
    if behind:
        parts.append(ear_svg)
    parts.append(body(body_, feet=feet))
    if body_extra:
        parts.append(body_extra)
    parts.append(head(head_))
    if pattern:
        parts += [note('vằn, đốm'), pattern]
    if not behind:
        parts.append(ear_svg)
    if face == 'cat':
        parts.append(nose_cat())
    elif face == 'dog':
        parts.append(nose_dog())
    elif face == 'bear':
        parts.append(nose_bear())
    elif face:
        parts.append(face)
    if cheeks_on:
        parts.append(cheeks())
    parts.append(eyes(eyes_y))
    if extra_front:
        parts.append(extra_front)
    parts.append('<!--x-->')
    add(key, note_, words, parts, looks, follow)


# chó: tai cụp, đuôi vẫy
DOG_TAIL = path('M67 84 C80 82 85 72 83 63 C82 58.5 87 57.5 88.5 62 C91.5 73 85 87 70 89 Z', '{A}', O, 3.5)
mammal('cho', 'chú chó ngồi', ['chó', 'cún', 'cẩu', 'puppy', 'dog', 'doggy'], [
    look('nau_nhat', C='#78350f', B=W, D=PINK),
    look('cam', H='#fdba74', A='#fdba74', S='#f97316', C='#c2410c', B=W, D=PINK, x=collar('#ef4444')),
    look('trang', C='#a16207', B=W, D=PINK, x=collar('#1d4ed8')),
    look('den', C='#1f2937', B='#d6a77a', D=PINK, K=W, x=collar('#ef4444')),
], ears='floppy', face='dog', tail=DOG_TAIL, follow={'A': 'M', 'S': 'D', 'H': 'L', 'C': 'X'})

# mèo: tai nhọn, đuôi dài
CAT_TAIL = tube('M66 87 C84 90 90 76 85 65 C82 58 86 53 91 57', '{A}', 5.5, 3)
mammal('meo', 'chú mèo ngồi', ['mèo', 'miu', 'mướp', 'kitty', 'kitten', 'cat'], [
    look(None, A='#fdba74', S='#f97316', H='#fef08a', B=W, D=PINK),
    look('xam', B=W, D=PINK, x=bow(30, 17)),
    look('den', B='#475569', D=PINK, K='#facc15', x=collar('#ef4444')),
    look('trang', B=W, D=PINK, x=collar('#38bdf8')),
], ears='pointy', face='cat', tail=CAT_TAIL)

# thỏ: tai dài, đầu thấp hơn
RHEAD = (50, 50, 29, 24)
RBODY = (50, 82, 20, 14)
rabbit_ears = '\n'.join([note('tai trái (dài)'), ellipse(38, 22, 7.5, 19, '{A}', O, 3.5, -10), ellipse(38.3, 23, 3.6, 13.5, '{D}', rot=-10),
                         note('tai phải (dài)'), ellipse(62, 22, 7.5, 19, '{A}', O, 3.5, 10), ellipse(61.7, 23, 3.6, 13.5, '{D}', rot=10)])
rabbit_face = '\n'.join([note('mũi'), path('M47.8 60.2 L52.2 60.2 L50 62.6 Z', HOT, O, 1.2), note('miệng'),
                         path('M50 62.6 L50 64 M46.6 63.8 Q48.4 66.4 50 64 Q51.6 66.4 53.4 63.8', 'none', O, 1.6),
                         note('răng'), rect(48.2, 64.6, 3.6, 3.2, W, st=O, sw=1.1)])
parts_r = [note('đuôi'), circle(70, 90, 6, '{B}', O, 3), rabbit_ears, body(RBODY), head(RHEAD), rabbit_face,
           cheeks(61, 19), eyes(53, 11, 4.5, 5.8), '<!--x-->']
add('tho', 'chú thỏ ngồi', ['thỏ', 'bunny', 'rabbit'], parts_r, [
    look('trang', B=W, D=PINK),
    look('nau_nhat', B=W, D=PINK, x=bow(62, 30)),
    look('xam', B=W, D=PINK),
])

# gấu: tai tròn
mammal('gau', 'chú gấu ngồi', ['gấu', 'gấu bông', 'teddy', 'bear'], [
    look('nau', B='#d6a77a', D=PINK),
    look('nau_nhat', B='#fde68a', D=PINK, x=bowtie('#ef4444')),
    look('trang', B=W, D=PINK, x=collar('#38bdf8')),
], ears='round', face='bear', tail=None)

# gấu trúc
panda_patch = '\n'.join([note('quầng mắt'), ellipse(37.5, 45, 9.5, 12, '{C}', rot=28), ellipse(62.5, 45, 9.5, 12, '{C}', rot=-28)])
panda_arms = '\n'.join([note('tay'), ellipse(31, 73, 6.5, 11, '{C}', O, 3, 18), ellipse(69, 73, 6.5, 11, '{C}', O, 3, -18)])
mammal('gau_truc', 'chú gấu trúc ngồi', ['gấu trúc', 'panda'], [
    look('trang', B=W, C='#1f2937', D=PINK, K=W),
    look('trang', B=W, C='#1f2937', D=PINK, K=W, x=bow(31, 17, '#ef4444')),
], ears=ears_round(inner='{C}', fill='{C}'), ears_behind=True, face='bear', pattern=panda_patch, feet='{C}', body_extra=panda_arms,
    follow={'A': 'M', 'S': 'D', 'H': 'L'})

# heo
PIG_EAR = 'M23 30 L20 9.5 Q21 6 24.5 8 L41 19.5 Z'
pig_ears = '\n'.join([note('tai trái'), path(PIG_EAR, '{A}', O, 3.5), path('M25 25 L23.5 13 L34 19.5 Z', '{C}'),
                      note('tai phải'), path(mirror_d(PIG_EAR), '{A}', O, 3.5), path(mirror_d('M25 25 L23.5 13 L34 19.5 Z'), '{C}')])
pig_face = '\n'.join([note('mũi heo'), ellipse(50, 54.5, 9, 6.5, '{C}', O, 2.2), ellipse(46.8, 54.5, 1.6, 2.5, '#7f1d1d'),
                      ellipse(53.2, 54.5, 1.6, 2.5, '#7f1d1d'), note('miệng'), path('M45.5 62.5 Q50 65 54.5 62.5', 'none', O, 1.8)])
PIG_TAIL = tube('M70 80 C77 79 81 73 77 70.5 C73.5 68.5 72.5 75 77.5 76', '{A}', 3, 2)
mammal('heo', 'chú heo con', ['heo', 'lợn', 'heo con', 'lợn con', 'pig', 'piggy'], [
    look('hong', B=W, C=HOT, D=HOT),
    look('hong', B=W, C=HOT, D=HOT, x=bow(30, 18, '#38bdf8')),
    look('kem', B=W, C='#d6a77a', D=PINK),
], ears=pig_ears, ears_behind=True, face=pig_face, tail=PIG_TAIL, cheeks_on=True)

# cáo
fox_face = '\n'.join([note('má trắng'), path('M21 45 Q35 43 50 56 Q65 43 79 45 Q77 61 63 65.5 Q50 68.5 37 65.5 Q23 61 21 45 Z', '{B}'),
                      note('mũi'), ellipse(50, 56.5, 3.4, 2.4, O), note('miệng'),
                      path('M50 58.5 L50 60 M46.5 59.8 Q48.3 62 50 60 Q51.7 62 53.5 59.8', 'none', O, 1.6)])
FOX_TAIL = '\n'.join([path('M64 86 C82 94 99 80 96 61 C94.5 51 87 46 81 50 C86 58 84 72 68 76 Z', '{A}', O, 3.5),
                      path('M96 61 C94.5 51 87 46 81 50 C84 54 85.5 58 86 62 C89.5 63.5 93 63 96 61 Z', '{B}'),
                      path('M64 86 C82 94 99 80 96 61 C94.5 51 87 46 81 50 C86 58 84 72 68 76 Z', 'none', O, 3.5)])
mammal('cao', 'chú cáo ngồi', ['cáo', 'fox'], [
    look('cam', B=W, D=PINK, C='#1f2937'),
    look('cam', B=W, D=PINK, C='#1f2937', x=collar('#38bdf8')),
    look('trang', B=W, D=PINK, C='#94a3b8'),
], ears=ears_pointy(inner='{C}'), ears_behind=True, face=fox_face, tail=FOX_TAIL, feet='{C}', cheeks_on=False)

# sói: dáng cáo, màu xám
mammal('soi', 'chú sói ngồi', ['sói', 'chó sói', 'wolf'], [
    look('xam', B=W, D=PINK, C='#475569'),
    look('den', B='#94a3b8', D=PINK, C='#0b1220', K='#facc15'),
], ears=ears_pointy(inner='{C}'), ears_behind=True, face=fox_face, tail=FOX_TAIL, cheeks_on=False)

# hổ: mèo màu cam có vằn, tai tròn
tiger_stripes = '\n'.join([path('M50 15.5 L50 23', 'none', '{C}', 3), path('M42.5 17 Q45 21 44 25', 'none', '{C}', 2.6),
                           path('M57.5 17 Q55 21 56 25', 'none', '{C}', 2.6),
                           path('M20.5 37 Q26 38.5 30 36.5', 'none', '{C}', 2.6), path('M21 44 Q25.5 44.5 28.5 43', 'none', '{C}', 2.4),
                           path('M79.5 37 Q74 38.5 70 36.5', 'none', '{C}', 2.6), path('M79 44 Q74.5 44.5 71.5 43', 'none', '{C}', 2.4),
                           path('M29.5 70 Q34 71 35 75', 'none', '{C}', 2.6), path('M70.5 70 Q66 71 65 75', 'none', '{C}', 2.6),
                           path('M29 79 Q33 79.5 34 83', 'none', '{C}', 2.4), path('M71 79 Q67 79.5 66 83', 'none', '{C}', 2.4)])
TIGER_TAIL = '\n'.join([tube('M66 87 C84 90 90 76 85 65 C82 58 86 53 91 57', '{A}', 5.5, 3),
                        line(81.5, 86, 84.5, 82, '{C}', 3), line(86.5, 77, 89.5, 75.5, '{C}', 3), line(84, 66.5, 87.5, 65, '{C}', 3)])
mammal('ho', 'chú hổ con', ['hổ', 'cọp', 'tiger'], [
    look('cam', B=W, D=PINK, C='#1f2937'),
    look('trang', B=W, D=PINK, C='#1f2937', S='#94a3b8'),
], ears=ears_round(r=9, inner='{B}', y=20, dx=23), ears_behind=True, face='cat', pattern=tiger_stripes, tail=TIGER_TAIL)

# sư tử: bờm
mane = [(50 + 33 * math.cos(math.radians(a)), 41 + 31 * math.sin(math.radians(a)), 9.5) for a in range(0, 360, 30)]
mane_svg = note('bờm') + '\n' + blob(mane, '{C}')
LION_TAIL = '\n'.join([tube('M67 88 C80 90 86 84 87 74', '{A}', 3.4, 2.2), ellipse(87.5, 71, 4.2, 5.6, '{C}', O, 2.5)])
mammal('su_tu', 'chú sư tử con', ['sư tử', 'lion'], [
    look('vang', B='#fef08a', C='#c2410c', D=PINK),
    look('nau_nhat', B='#fde68a', C='#78350f', D=PINK),
], ears=mane_svg + '\n' + ears_round(r=8, inner='{C}', y=19, dx=22), ears_behind=True, face='bear', tail=LION_TAIL)

# khỉ: mặt sáng hình trái tim, tai hai bên
monkey_face = '\n'.join([note('mặt'), path('M50 33 C41 24 25 30 26.5 44 C27.5 52 31 57 36 59 C42 66.5 58 66.5 64 59 C69 57 72.5 52 73.5 44 C75 30 59 24 50 33 Z', '{B}'),
                         note('mũi'), ellipse(47.6, 53, 1.2, 1.6, O), ellipse(52.4, 53, 1.2, 1.6, O), note('miệng'),
                         path('M42 57 Q50 63.5 58 57', 'none', O, 1.9)])
MONKEY_TAIL = tube('M66 88 C86 92 92 76 84 70 C78 66 74 73 79 76', '{A}', 4, 2.5)
mammal('khi', 'chú khỉ con', ['khỉ', 'monkey'], [
    look('nau', B='#fde68a', D=PINK),
    look('nau', B='#fde68a', D=PINK, x=bow(50, 14, '#ef4444')),
], ears=ears_side(inner='{B}'), ears_behind=True, face=monkey_face, tail=MONKEY_TAIL, eyes_y=44)

# chuột: tai tròn to
mouse_face = '\n'.join([note('mũi'), circle(50, 52.5, 2.6, HOT, O, 1.2), note('miệng'),
                        path('M50 55 L50 56.2 M46.4 56 Q48.3 58.6 50 56.2 Q51.7 58.6 53.6 56', 'none', O, 1.6),
                        note('răng'), rect(48.3, 57.4, 3.4, 3, W, st=O, sw=1.1), note('ria'),
                        line(31, 53, 15, 50, O, 1.5), line(31, 56.5, 15, 58, O, 1.5), line(69, 53, 85, 50, O, 1.5), line(69, 56.5, 85, 58, O, 1.5)])
MOUSE_TAIL = tube('M68 88 C84 93 93 84 88 74 C85.5 68 90 63.5 94.5 66', '{D}', 2.6, 1.8)
mammal('chuot', 'chú chuột nhỏ', ['chuột', 'mouse', 'rat'], [
    look('xam', B=W, D=PINK),
    look('trang', B=W, D=PINK, x=bow(50, 14, '#ef4444')),
    look('nau_nhat', B=W, D=PINK),
], ears=ears_round(r=13, inner='{D}', y=18, dx=26), ears_behind=True, face=mouse_face, tail=MOUSE_TAIL)

# bò sữa
cow_ears = '\n'.join([note('sừng'), path('M33 19 Q28 9 34 5 Q35 12 39.5 16 Z', '#fde68a', O, 2.5), path(mirror_d('M33 19 Q28 9 34 5 Q35 12 39.5 16 Z'), '#fde68a', O, 2.5),
                      note('tai'), ellipse(17, 33, 9, 4.8, '{A}', O, 3, 25), ellipse(17.5, 33, 5, 2.4, '{D}', rot=25),
                      ellipse(83, 33, 9, 4.8, '{A}', O, 3, -25), ellipse(82.5, 33, 5, 2.4, '{D}', rot=-25)])
cow_spots = '\n'.join([path('M58 16 C66 13 74 18 73 25 C71 31 62 30 60 25 C58 22 55 19 58 16 Z', '{C}'),
                       path('M24 31 C27 26 33 28 32 34 C31 39 25 39 23 36 Z', '{C}'),
                       path('M60 70 C67 67 72 72 70 78 C68 83 61 82 59 77 Z', '{C}')])
cow_face = '\n'.join([note('mõm'), ellipse(50, 56, 15, 9, '{D}', O, 2.5), ellipse(44.5, 56, 2, 2.8, '#7f1d1d'), ellipse(55.5, 56, 2, 2.8, '#7f1d1d'),
                      note('miệng'), path('M45 61.5 Q50 63.5 55 61.5', 'none', O, 1.6)])
COW_TAIL = '\n'.join([tube('M68 86 C80 88 85 82 86 72', '{A}', 3, 2), ellipse(86.5, 69.5, 3.6, 5, '{C}', O, 2.4)])
mammal('bo', 'chú bò sữa', ['bò', 'bò sữa', 'con bê', 'cow'], [
    look('trang', C='#1f2937', D=PINK, B=W),
    look('nau_nhat', C='#78350f', D=PINK, B=W, x=collar('#ef4444')),
], ears=cow_ears, ears_behind=True, face=cow_face, pattern=cow_spots, tail=COW_TAIL, cheeks_on=False, eyes_y=41)

# cừu: lông xù
wool_body = [(50 + 19 * math.cos(math.radians(a)), 79 + 9 * math.sin(math.radians(a)), 7) for a in range(0, 360, 36)]
wool_cap = [(50 + 20 * math.cos(math.radians(a)), 43 + 17 * math.sin(math.radians(a)), 8) for a in range(180, 361, 30)]
sheep = [note('chân'), rect(37, 82, 7, 15, '{C}', 2, O, 3), rect(56, 82, 7, 15, '{C}', 2, O, 3),
         note('thân (lông)'), blob(wool_body + [(50, 79, 16)], '{A}'), ellipse(60, 83, 8, 4.5, '{S}'),
         note('tai'), ellipse(26, 47, 9.5, 5, '{C}', O, 3, 20), ellipse(74, 47, 9.5, 5, '{C}', O, 3, -20),
         note('mặt'), ellipse(50, 50, 18.5, 18.5, '{B}', O, 3.2),
         note('lông đầu'), blob(wool_cap + [(50, 26, 9)], '{A}'), ellipse(40, 24, 4.6, 2.6, '{H}', rot=-20),
         note('mũi, miệng'), path('M46.5 61 Q50 63.5 53.5 61', 'none', O, 1.8), path('M50 59 L50 61.7', 'none', O, 1.8),
         cheeks(58, 12).replace('rx="4.8"', 'rx="3.6"'), eyes(51.5, 8, 3.8, 5, ring=False), '<!--x-->']
add('cuu', 'chú cừu lông xù', ['cừu', 'sheep', 'lamb'], sheep, [
    look('trang', B='#fde68a', C='#1f2937', D=PINK, S='#e5e7eb'),
    look('trang', B='#d6a77a', C='#78350f', D=PINK, S='#e5e7eb', x=bow(50, 70, '#38bdf8', 0.7)),
    look('hong', B='#fde68a', C='#1f2937', D=HOT),
])

# voi: tai to, vòi
el_ears = '\n'.join([note('tai trái'), ellipse(20, 44, 15, 18, '{A}', O, 3.5, -10), ellipse(21, 44, 9, 12, '{D}', rot=-10),
                     note('tai phải'), ellipse(80, 44, 15, 18, '{A}', O, 3.5, 10), ellipse(79, 44, 9, 12, '{D}', rot=10)])
el_face = '\n'.join([note('ngà'), path('M41 57 Q38 63 41.5 66 Q42.5 61 44.5 58.5 Z', W, O, 1.8), path(mirror_d('M41 57 Q38 63 41.5 66 Q42.5 61 44.5 58.5 Z'), W, O, 1.8),
                     note('vòi'), path('M44 46 C44 56 46 64 49 70 C51 74 56 74 57 70 C57.5 68 55 67 54 68.5 C52 66 52 58 56 46 Z', '{A}', O, 3),
                     line(47, 58, 52.5, 58, '{S}', 1.4), line(48, 63, 53, 63, '{S}', 1.4)])
mammal('voi', 'chú voi con', ['voi', 'elephant'], [
    look('xam', B=W, D=PINK),
    look('xanh_troi', B=W, D=PINK, x=bow(50, 15, HOT)),
], ears=el_ears, ears_behind=True, face=el_face, tail=None, eyes_y=41, cheeks_on=True)


# ---------------------------------------------------------------- other animals
def eye1(cx, cy, rx=3.8, ry=5):
    return '\n'.join([note('mắt'), ellipse(cx, cy, rx, ry, O), circle(cx - 1.3, cy - 2.1, 1.6, W), circle(cx + 1.1, cy + 2.2, 0.8, W)])


def band(cx, cy, rx, ry, y0, y1, fill):
    """The part of an ellipse between two heights (stripes)."""
    def xs(y):
        t = max(0.0, 1 - ((y - cy) / ry) ** 2)
        return rx * math.sqrt(t)
    ys = [y0 + (y1 - y0) * i / 6 for i in range(7)]
    pts = [(cx - xs(y), y) for y in ys] + [(cx + xs(y), y) for y in reversed(ys)]
    return poly(pts, fill)


def outline_union(shape_fill, shape_line):
    return shape_fill + '\n' + shape_line


# gà
TOES = 'M%s 96.5 L%s 94 L%s 96.5'
hen = [note('mào'), blob([(42, 24, 6), (50, 19.5, 7), (58, 24, 6)], '#ef4444'),
       note('chân'), tube('M42 86 L42 94', '#f97316', 2.6, 1.6), tube('M58 86 L58 94', '#f97316', 2.6, 1.6),
       tube(TOES % (37.5, 42, 46.5), '#f97316', 2.2, 1.4), tube(TOES % (53.5, 58, 62.5), '#f97316', 2.2, 1.4),
       note('thân'), ellipse(50, 58, 30, 32, '{A}'), shade(50, 58, 30, 32, -10, 105, 1.2, '{S}'), ellipse(36, 37, 6, 3.4, '{H}', rot=-35),
       ellipse(50, 58, 30, 32, 'none', O, 3.5),
       note('cánh trái'), ellipse(23, 64, 7.5, 12.5, '{A}', O, 3.2, 22), note('cánh phải'), ellipse(77, 64, 7.5, 12.5, '{A}', O, 3.2, -22),
       cheeks(57, 17), eyes(46, 10, 4.2, 5.4),
       note('mỏ'), poly([(44.5, 55.5), (50, 52.5), (55.5, 55.5), (50, 62)], '#f97316', O, 2),
       note('yếm'), ellipse(50, 65.5, 2.8, 3.8, '#ef4444', O, 1.6), '<!--x-->']
add('ga', 'chú gà mái', ['gà', 'gà con', 'gà mái', 'gà trống', 'chicken', 'hen', 'chick', 'rooster'], hen, [
    look('trang', D=PINK),
    look('nau_nhat', D=PINK),
    look('vang', D=PINK, x=bow(36, 30, HOT, 0.7)),
])

# vịt (nhìn ngang, quay phải)
duck = [note('đuôi'), path('M25 63 L10 45 Q21 50 33 56 Z', '{A}', O, 3.5),
        note('thân'), ellipse(50, 67, 32, 21, '{A}'), shade(50, 67, 32, 21, -5, 110, 1.2, '{S}'), ellipse(50, 67, 32, 21, 'none', O, 3.5),
        note('cánh'), path('M26 59 Q42 80 62 63 Q46 68 26 59 Z', '{S}', O, 2.2),
        note('đầu'), circle(66, 36, 17, '{A}'), shade(66, 36, 17, 17, -10, 100, 1.22, '{S}'), ellipse(58, 27, 4.5, 2.6, '{H}', rot=-35),
        circle(66, 36, 17, 'none', O, 3.5),
        note('mỏ'), path('M78 38 Q92 33 96 40 Q91 47 78 45 Z', '#f97316', O, 2.6), path('M80 41.6 Q88 42.2 94.5 40.6', 'none', '#c2410c', 1.4),
        note('má'), ellipse(73, 45.5, 3.6, 2.3, '{D}'), eye1(70, 32), '<!--x-->']
add('vit', 'chú vịt vàng', ['vịt', 'vịt con', 'duck', 'duckling'], duck, [
    look('vang', D=PINK),
    look('trang', D=PINK),
    look('vang', D=PINK, x=bow(64, 19, '#38bdf8', 0.7)),
])

# cá (nhìn ngang, quay phải)
fish = [note('vây đuôi'), path('M28 50 L9 32 Q4 50 9 68 Z', '{C}', O, 3.5),
        note('vây lưng'), path('M36 34 Q45 6 70 30 Z', '{C}', O, 3.5),
        note('vây bụng'), path('M45 70 Q50 85 63 72 Z', '{C}', O, 3),
        note('thân'), ellipse(55, 50, 32, 24, '{A}'), ellipse(55, 61, 22, 8.5, '{B}'), shade(55, 50, 32, 24, -5, 112, 1.2, '{S}'),
        ellipse(46, 35.5, 9, 3.4, '{H}', rot=-12), ellipse(55, 50, 32, 24, 'none', O, 3.5),
        note('vảy'), path('M39 44 Q43.5 49 39 54', 'none', '{S}', 2.2), path('M47 41 Q52 48 47 55', 'none', '{S}', 2.2),
        note('mang'), path('M63.5 38 Q58 49 63.5 60', 'none', '{S}', 2.2),
        note('mắt'), circle(72, 44, 7.5, W, O, 2.5), circle(73.6, 44.6, 4.3, O), circle(72.2, 42.8, 1.6, W),
        note('má'), ellipse(76.5, 54.5, 3.4, 2.2, '{D}'), note('miệng'), path('M84.5 52.5 Q88.5 55 85.5 57.5', 'none', O, 2), '<!--x-->']
add('ca', 'chú cá nhỏ', ['cá', 'cá vàng', 'cá con', 'fish', 'goldfish'], fish, [
    look('cam', B='#fdba74', C='#facc15', D=PINK),
    look('xanh_troi', B='#a5f3fc', C='#facc15', D=PINK),
    look('vang', B='#fef08a', C='#f97316', D=PINK),
    look('tim', B='#f9a8d4', C='#38bdf8', D=PINK),
], follow={'A': 'M', 'S': 'D', 'H': 'L', 'B': 'L'})

# ếch
FROG_BODY = (50, 56, 36, 26)
frog = [note('chân sau'), ellipse(17, 74, 9, 13, '{A}', O, 3.5, -25), ellipse(83, 74, 9, 13, '{A}', O, 3.5, 25),
        note('u mắt'), circle(33, 28, 12.5, '{A}', O, 3.5), circle(67, 28, 12.5, '{A}', O, 3.5),
        note('thân'), ellipse(50, 56, 36, 26, '{A}'), ellipse(50, 70, 21, 11, '{B}'), shade(50, 56, 36, 26, -5, 110, 1.2, '{S}'),
        ellipse(50, 56, 36, 26, 'none', O, 3.5), circle(33, 28, 10.7, '{A}'), circle(67, 28, 10.7, '{A}'),
        ellipse(26, 22, 4, 2.4, '{H}', rot=-30),
        note('mắt'), circle(33, 28, 7.6, W), circle(67, 28, 7.6, W), circle(34, 29, 4.6, O), circle(66, 29, 4.6, O),
        circle(32.6, 27.2, 1.6, W), circle(64.6, 27.2, 1.6, W),
        note('miệng'), path('M33 52 Q50 64 67 52', 'none', O, 2.2), cheeks(54, 24),
        note('chân trước'), ellipse(36, 83, 9, 5.5, '{A}', O, 3), ellipse(64, 83, 9, 5.5, '{A}', O, 3),
        line(33, 85, 33, 88, O, 1.5), line(38, 85, 38, 88, O, 1.5), line(62, 85, 62, 88, O, 1.5), line(67, 85, 67, 88, O, 1.5), '<!--x-->']
add('ech', 'chú ếch xanh', ['ếch', 'nhái', 'cóc', 'frog', 'toad'], frog, [
    look('xanh_la', B='#fef08a', D=PINK),
    look('xanh_troi', B='#a5f3fc', D=PINK),
    look('xanh_la', B='#fef08a', D=PINK, x=bow(50, 34, '#ef4444', 0.8)),
])

# rùa (nhìn ngang, quay phải)
DOME = 'M16 68 Q16 25 50 24 Q84 25 84 68 Z'
turtle = [note('đuôi'), poly([(20, 66), (7, 71), (20, 73)], '{B}', O, 2.5),
          note('chân'), ellipse(28, 75, 8.5, 7, '{B}', O, 3), ellipse(68, 75, 8.5, 7, '{B}', O, 3),
          note('đầu'), circle(84.5, 51, 13, '{B}', O, 3.5),
          note('mai'), path(DOME, '{A}'), path('M84 68 Q84 41 66 30 Q79 45 77 68 Z', '{S}'), ellipse(33, 37, 9, 4, '{H}', rot=-32),
          poly([(58.7, 42), (58.7, 52), (50, 57), (41.3, 52), (41.3, 42), (50, 37)], '{H}', '{S}', 2.4),
          line(41.3, 52, 27, 62, '{S}', 2.4), line(58.7, 52, 73, 62, '{S}', 2.4), line(41.3, 42, 27, 35, '{S}', 2.4),
          line(58.7, 42, 73, 35, '{S}', 2.4), line(50, 37, 50, 25, '{S}', 2.4),
          path(DOME, 'none', O, 3.5), note('viền mai'), rect(12, 63.5, 76, 8, '{S}', 4, O, 3),
          eye1(88, 47.5, 3.2, 4.3), note('miệng'), path('M86 56 Q90.5 58.5 95 55', 'none', O, 1.8), ellipse(82.5, 54, 2.8, 1.8, '{D}'), '<!--x-->']
add('rua', 'chú rùa con', ['rùa', 'turtle', 'tortoise'], turtle, [
    look('nau', B='#86efac', D=PINK),
    look('xanh_la', B='#fef08a', D=PINK),
])

# rắn
snake = [note('khoanh dưới'), ellipse(50, 82, 32, 11, '{A}', O, 3.5), ellipse(56, 85.5, 19, 4.5, '{S}'),
         note('khoanh giữa'), ellipse(50, 70, 24, 9, '{A}', O, 3.5),
         note('thân ngóc lên'), tube('M61 69 C67 58 58 50 50 46', '{A}', 11, 3),
         note('đốm'), circle(29, 80, 2.4, '{C}'), circle(42, 85, 2.4, '{C}'), circle(71, 80, 2.4, '{C}'), circle(37, 69, 2.2, '{C}'),
         circle(51, 73, 2.2, '{C}'), circle(62.5, 58, 2.2, '{C}'),
         note('đầu'), ellipse(50, 36, 18, 13.5, '{A}', O, 3.5), ellipse(42, 29.5, 5, 2.6, '{H}', rot=-20),
         note('lưỡi'), path('M50 49 L50 55.5 M50 55.5 L47 59 M50 55.5 L53 59', 'none', '#ef4444', 2),
         cheeks(41, 12), eyes(35, 7.5, 3.8, 4.8, ring=False), note('miệng'), path('M46 44 Q50 46.5 54 44', 'none', O, 1.6), '<!--x-->']
add('ran', 'chú rắn cuộn', ['rắn', 'snake'], snake, [
    look('xanh_la', C='#facc15', D=PINK),
    look('tim', C='#facc15', D=PINK),
    look('vang', C='#78350f', D=PINK),
])


def spikes(cx, cy, rx, ry, angles, size, fill):
    out = []
    for a in angles:
        r = math.radians(a)
        px, py = cx + rx * math.cos(r), cy + ry * math.sin(r)
        nx, ny = math.cos(r) / rx, math.sin(r) / ry
        ln = math.hypot(nx, ny)
        nx, ny = nx / ln, ny / ln
        tx, ty = -ny, nx
        out.append(poly([(px - tx * size * 0.55 - nx * 2, py - ty * size * 0.55 - ny * 2), (px + nx * size, py + ny * size),
                         (px + tx * size * 0.55 - nx * 2, py + ty * size * 0.55 - ny * 2)], fill, O, 2.6))
    return '\n'.join(out)


DINO_HEAD = 'M40 40 C38 22 52 14 66 16 C80 18 92 26 92 40 C92 50 84 54 72 54 C60 56 44 54 40 40 Z'


def dino_parts(wings=False, horns=False):
    parts = []
    if wings:
        parts += [note('cánh'), path('M44 58 L3 26 Q11 33 13 41 L11 7 Q21 19 23 30 L33 5 Q37 27 47 50 Z', '{C}', O, 3),
                  line(44, 58, 11, 7, O, 1.8), line(44, 58, 33, 5, O, 1.8)]
    parts += [note('đuôi'), path('M30 70 C18 73 8 81 3 91 C16 89 29 85 39 80 Z', '{A}', O, 3.5),
              note('gai lưng'), spikes(47, 68, 23, 20, [185, 210, 235], 9, '{C}'), spikes(64, 36, 27, 21, [215, 245, 275], 8, '{C}')]
    if horns:
        parts += [note('sừng'), poly([(60, 18), (58, 4), (67, 16)], '#fef08a', O, 2.4), poly([(70, 18), (72, 5), (77, 19)], '#fef08a', O, 2.4)]
    parts += [note('thân'), ellipse(47, 68, 23, 20, '{A}'), ellipse(54, 74, 12, 11, '{B}'), shade(47, 68, 23, 20, -10, 100, 1.22, '{S}'),
              ellipse(47, 68, 23, 20, 'none', O, 3.5),
              note('chân'), rect(33, 80, 10, 15, '{A}', 3, O, 3.2), rect(51, 80, 10, 15, '{A}', 3, O, 3.2),
              note('đầu'), path(DINO_HEAD, '{A}'), path('M92 40 C92 50 84 54 72 54 C64 55 54 54 47 50 C58 50 74 50 84 44 C88 42 91 40 92 40 Z', '{S}'),
              ellipse(54, 22, 6, 3, '{H}', rot=-15), path(DINO_HEAD, 'none', O, 3.5),
              note('tay'), ellipse(62, 64, 6, 3.4, '{A}', O, 2.6, 35),
              eye1(68, 30, 4.2, 5.6), note('mũi'), ellipse(86, 33, 1.3, 1.8, O),
              note('miệng'), path('M68 45 Q79 50 89 44', 'none', O, 2), poly([(74, 47), (76, 51.5), (78, 47.8)], W, O, 1.2),
              note('má'), ellipse(73, 39, 3.6, 2.4, '{D}'), '<!--x-->']
    return parts


add('khung_long', 'chú khủng long con', ['khủng long', 'dino', 'dinosaur', 't-rex', 'trex'], dino_parts(), [
    look('xanh_la', B='#fef08a', C='#f97316', D=PINK),
    look('xanh_troi', B='#a5f3fc', C='#facc15', D=PINK),
    look('tim', B='#f9a8d4', C='#facc15', D=PINK),
])
add('rong', 'chú rồng con', ['rồng', 'dragon'], dino_parts(wings=True, horns=True), [
    look('do', B='#fef08a', C='#f97316', D=PINK),
    look('xanh_la', B='#fef08a', C='#38bdf8', D=PINK),
    look('tim', B='#f9a8d4', C='#facc15', D=PINK),
])

# ong
bee = [note('ngòi'), poly([(46, 82), (54, 82), (50, 92)], '#1f2937', O, 2.4),
       note('cánh'), ellipse(20, 36, 9, 15, '#a5f3fc', O, 3, -55), ellipse(80, 36, 9, 15, '#a5f3fc', O, 3, 55),
       ellipse(18, 33, 3.4, 6, W, rot=-55), ellipse(78, 33, 3.4, 6, W, rot=55),
       note('râu'), path('M43 33 Q40 22 34 17', 'none', O, 2.2), circle(33.5, 16, 3, O), path('M57 33 Q60 22 66 17', 'none', O, 2.2), circle(66.5, 16, 3, O),
       note('thân'), ellipse(50, 58, 30, 27, '{A}'), band(50, 58, 30, 27, 66, 72.5, '{C}'), band(50, 58, 30, 27, 77.5, 83, '{C}'),
       shade(50, 58, 30, 27, -10, 100, 1.22, '{S}'), ellipse(36, 41, 6, 3.4, '{H}', rot=-30), ellipse(50, 58, 30, 27, 'none', O, 3.5),
       cheeks(59, 18), eyes(51, 10, 4.2, 5.4), note('miệng'), path('M45.5 60 Q50 64 54.5 60', 'none', O, 1.9), '<!--x-->']
add('ong', 'chú ong vàng', ['ong', 'ong mật', 'bee'], bee, [
    look('vang', C='#1f2937', D=PINK),
    look('cam', C='#1f2937', D=PINK),
])

# bướm
bfly = [note('cánh trên'), ellipse(29, 36, 22, 17, '{A}', O, 3.5, -35), ellipse(71, 36, 22, 17, '{A}', O, 3.5, 35),
        note('cánh dưới'), ellipse(33, 67, 15, 13, '{A}', O, 3.5, 25), ellipse(67, 67, 15, 13, '{A}', O, 3.5, -25),
        note('hoa văn'), ellipse(27, 34, 10, 7, '{B}', rot=-35), ellipse(73, 34, 10, 7, '{B}', rot=35), circle(33, 68, 5.5, '{C}'), circle(67, 68, 5.5, '{C}'),
        circle(15, 27, 2.6, W), circle(85, 27, 2.6, W), circle(22, 47, 2.2, W), circle(78, 47, 2.2, W),
        note('thân'), ellipse(50, 58, 5.5, 22, '#1f2937', O, 2.5), circle(50, 31, 8, '#1f2937', O, 2.5),
        note('râu'), path('M47 25 Q42 13 34 10', 'none', O, 2), circle(34, 10, 2.6, O), path('M53 25 Q58 13 66 10', 'none', O, 2), circle(66, 10, 2.6, O),
        note('mắt'), circle(47, 30.5, 1.7, W), circle(53, 30.5, 1.7, W), '<!--x-->']
add('buom', 'chú bướm', ['bướm', 'bươm bướm', 'butterfly'], bfly, [
    look('xanh_troi', B='#a5f3fc', C='#1d4ed8'),
    look('cam', B='#fdba74', C='#1f2937'),
    look('hong', B=W, C=HOT),
    look('vang', B='#fef08a', C='#f97316'),
], follow={'A': 'M', 'S': 'D', 'H': 'L', 'B': 'L', 'C': 'D'})

# chim cánh cụt
peng = [note('chân'), ellipse(40, 92, 8, 4, '#f97316', O, 2.5), ellipse(60, 92, 8, 4, '#f97316', O, 2.5),
        note('cánh'), ellipse(22, 61, 7, 16, '{A}', O, 3.5, 20), ellipse(78, 61, 7, 16, '{A}', O, 3.5, -20),
        note('thân'), ellipse(50, 56, 28, 36, '{A}'), shade(50, 56, 28, 36, -10, 100, 1.2, '{S}'), ellipse(36, 31, 6, 3.4, '{H}', rot=-35),
        note('bụng, mặt trắng'), ellipse(50, 67, 19, 23, '{B}'),
        path('M50 41 C44 31 30 34 31 46 C32 54 39 57 44 59 L56 59 C61 57 68 54 69 46 C70 34 56 31 50 41 Z', '{B}'),
        ellipse(50, 56, 28, 36, 'none', O, 3.5),
        cheeks(54, 13), eyes(47, 8, 3.8, 5, ring=False),
        note('mỏ'), poly([(45.5, 51.5), (54.5, 51.5), (50, 57.5)], '#f97316', O, 2), '<!--x-->']
add('canh_cut', 'chú chim cánh cụt', ['chim cánh cụt', 'cánh cụt', 'penguin'], peng, [
    look('den', B=W, D=PINK),
    look('xanh_duong', B=W, D=PINK, x=collar('#ef4444').replace('M34 62.5 Q50 72.5 66 62.5', 'M33 64 Q50 73 67 64').replace('71.2', '72')),
])

# cú
owl = [note('tai'), poly([(25, 32), (21, 8), (41, 21)], '{A}', O, 3.5), poly([(75, 32), (79, 8), (59, 21)], '{A}', O, 3.5),
       note('cánh'), ellipse(22, 62, 9, 18, '{S}', O, 3.5, 12), ellipse(78, 62, 9, 18, '{S}', O, 3.5, -12),
       note('chân'), tube('M40 88 L38 95 M40 88 L42 95', '#f97316', 2.2, 1.4), tube('M60 88 L58 95 M60 88 L62 95', '#f97316', 2.2, 1.4),
       note('thân'), ellipse(50, 56, 30, 34, '{A}'), ellipse(50, 72, 16, 16, '{B}'), shade(50, 56, 30, 34, -10, 100, 1.2, '{S}'),
       path('M43 68 L45.5 71.5 L48 68 M52 68 L54.5 71.5 L57 68 M47.5 76 L50 79.5 L52.5 76', 'none', '{S}', 1.8),
       ellipse(50, 56, 30, 34, 'none', O, 3.5),
       note('vòng mắt'), circle(38, 44, 12, '{B}', O, 2.5), circle(62, 44, 12, '{B}', O, 2.5),
       note('mắt'), circle(38, 45, 7, O), circle(62, 45, 7, O), circle(35.8, 42.2, 2.4, W), circle(59.8, 42.2, 2.4, W),
       circle(40.4, 48, 1.1, W), circle(64.4, 48, 1.1, W),
       note('mỏ'), poly([(46, 53), (54, 53), (50, 60.5)], '#f97316', O, 2), cheeks(57, 19), '<!--x-->']
add('cu', 'chú cú mèo', ['cú', 'cú mèo', 'chim cú', 'owl'], owl, [
    look('nau', B='#fde68a', D=PINK),
    look('xam', B=W, D=PINK),
    look('trang', B=W, D=PINK, S='#94a3b8'),
])


# ---------------------------------------------------------------- things
def face(y=50, dx=9, small=False):
    r = 0.75 if small else 1.0
    return '\n'.join([cheeks(y + 6, dx + 7), eyes(y, dx, 3.6 * r, 4.6 * r, ring=False), note('miệng'),
                      path('M%s %s Q50 %s %s %s' % (n(50 - 4 * r), n(y + 6), n(y + 10), n(50 + 4 * r), n(y + 6)), 'none', O, 1.8)])


def star(cx, cy, R, r, k=5, rot=-90):
    pts = []
    for i in range(k * 2):
        a = math.radians(rot + i * 180 / k)
        rad = R if i % 2 == 0 else r
        pts.append((cx + rad * math.cos(a), cy + rad * math.sin(a)))
    return pts


# cây
canopy = [(50, 36, 22), (29, 47, 15), (71, 47, 15), (35, 24, 13), (65, 24, 13), (50, 55, 16)]
tree = [note('thân cây'), path('M41 96 L44 60 L56 60 L59 96 Z', '#a16207', O, 3.5), path('M53 62 L56 62 L58.5 94 L54 94 Z', '#78350f'),
        note('tán lá'), blob(canopy, '{A}'), circle(60, 58, 12, '{S}'), circle(73, 50, 9, '{S}'), circle(50, 36, 20, '{A}'),
        circle(35, 25, 6, '{H}'), circle(28, 44, 4.5, '{H}'), circle(50, 18, 4, '{H}'), '<!--x-->']
apples = note('quả') + '\n' + '\n'.join(circle(x, y, 4.2, '#ef4444', O, 2) for x, y in ((38, 38), (60, 30), (66, 52), (44, 56), (28, 50)))
add('cay', 'cái cây xanh', ['cây', 'cái cây', 'cây xanh', 'cây cối', 'tree'], tree, [
    look('xanh_la'),
    look('xanh_la', x=apples),
    look('hong'),
    look('cam'),
], weak=True)

# hoa
petals = '\n'.join(ellipse(50 + 15 * math.cos(math.radians(a)), 38 + 15 * math.sin(math.radians(a)), 9.5, 12.5, '{A}', O, 3, a + 90)
                   for a in range(-90, 270, 60))
flower = [note('thân'), tube('M50 96 Q47 76 50 52', '#22c55e', 4, 2.5),
          note('lá'), path('M49 82 Q35 70 26 77 Q36 90 49 84 Z', '#22c55e', O, 2.8), path('M51 72 Q65 60 74 67 Q64 80 51 74 Z', '#22c55e', O, 2.8),
          note('cánh hoa'), petals, ellipse(43, 25, 3, 5, '{H}', rot=-20),
          note('nhụy'), circle(50, 38, 10, '{C}', O, 3), circle(47, 35, 3, '#fef08a'), '<!--x-->']
add('hoa', 'bông hoa', ['hoa', 'bông hoa', 'đóa hoa', 'flower'], flower, [
    look('hong', C='#facc15'),
    look('do', C='#facc15'),
    look('vang', C='#a16207'),
    look('hong', C='#facc15', x=face(37, 4.5, small=True).replace(cheeks(43, 11.5), '')),
])

# nấm
CAP = 'M12 60 Q14 18 50 16 Q86 18 88 60 Q50 70 12 60 Z'
mush = [note('thân nấm'), path('M37 62 Q34 88 42 93 L58 93 Q66 88 63 62 Z', '#fde68a', O, 3.5), path('M56 64 L63 62 Q65 86 58 92 L55 92 Q60 80 56 64 Z', '#d6a77a'),
        note('mũ nấm'), path(CAP, '{A}'), path('M88 60 Q86 22 56 16.5 Q78 30 78 62 Z', '{S}'), ellipse(27, 32, 7, 4, '{H}', rot=-40), path(CAP, 'none', O, 3.5),
        note('chấm trắng'), circle(32, 39, 6, W), circle(55, 28, 7, W), circle(73, 44, 5, W), circle(47, 52, 4.5, W), '<!--x-->']
add('nam', 'cây nấm', ['nấm', 'cây nấm', 'mushroom'], mush, [
    look('do'),
    look('do', x=face(77, 5, small=True).replace(cheeks(83, 12), cheeks(82, 11.5))),
    look('nau'),
    look('tim'),
])

# nhà
house = [note('ống khói'), rect(63, 16, 10, 20, '#94a3b8', None, O, 3.5),
         note('tường'), rect(22, 46, 56, 47, '#fde68a', None, O, 3.5), rect(66, 48, 10, 43, '#d6a77a'),
         note('mái'), poly([(11, 51), (50, 13), (89, 51)], '{A}', O, 3.5), poly([(50, 13), (89, 51), (78, 51), (50, 24)], '{S}'),
         poly([(11, 51), (50, 13), (89, 51)], 'none', O, 3.5),
         note('cửa'), rect(42, 64, 16, 29, '#a16207', 3, O, 3), circle(54, 79, 1.8, '#facc15'),
         note('cửa sổ'), rect(26, 56, 12, 12, '#38bdf8', 1, O, 2.6), line(32, 56, 32, 68, O, 1.6), line(26, 62, 38, 62, O, 1.6),
         rect(62, 56, 12, 12, '#38bdf8', 1, O, 2.6), line(68, 56, 68, 68, O, 1.6), line(62, 62, 74, 62, O, 1.6), '<!--x-->']
add('nha', 'ngôi nhà nhỏ', ['nhà', 'ngôi nhà', 'căn nhà', 'nhà ở', 'house', 'home'], house, [
    look('do'),
    look('xanh_troi'),
    look('cam'),
])

# kiếm (dựng đứng rồi xoay 45°)
sword = ['<g transform="rotate(45 50 50)">', note('lưỡi kiếm'), poly([(44, 62), (44, 15), (50, 4), (56, 15), (56, 62)], '{A}'),
         poly([(50, 4), (56, 15), (56, 62), (50, 62)], '{S}'), poly([(44, 60), (44, 16), (47.5, 9), (47.5, 60)], '{H}'),
         poly([(44, 62), (44, 15), (50, 4), (56, 15), (56, 62)], 'none', O, 3.2),
         note('chuôi'), rect(45, 70, 10, 18, '#a16207', None, O, 3), line(45, 75, 55, 75, '#78350f', 1.8), line(45, 81, 55, 81, '#78350f', 1.8),
         note('đốc kiếm'), rect(31, 62, 38, 9, '{C}', 3, O, 3), circle(50, 66.5, 3.2, '#ef4444', O, 1.6),
         circle(50, 92, 5, '{C}', O, 3), '</g>', '<!--x-->']
add('kiem', 'thanh kiếm', ['kiếm', 'thanh kiếm', 'gươm', 'đao', 'sword', 'blade'], sword, [
    look('bac', C='#facc15'),
    look('vang', C='#a16207'),
    look('xanh_troi', C='#e5e7eb'),
])

# khiên
SHIELD = 'M50 8 L84 18 Q86 58 50 92 Q14 58 16 18 Z'
shield = [note('khiên'), path(SHIELD, '{A}'), path('M50 8 L84 18 Q86 58 50 92 Z', '{S}'), path(SHIELD, 'none', O, 3.5),
          path('M50 15 L78 23 Q79 55 50 84 Q21 55 22 23 Z', 'none', '{C}', 3.2),
          note('ngôi sao'), poly(star(50, 47, 15, 6.5), '{C}', O, 2.6), '<!--x-->']
add('khien', 'cái khiên', ['khiên', 'cái khiên', 'tấm khiên', 'shield'], shield, [
    look('xanh_duong', C='#facc15'),
    look('do', C='#facc15'),
    look('bac', C='#ef4444'),
])

# rương
chest = [note('nắp'), path('M14 46 L14 34 Q14 18 50 18 Q86 18 86 34 L86 46 Z', '{A}', O, 3.5), path('M70 21 Q86 24 86 34 L86 46 L74 46 Z', '{S}'),
         path('M14 46 L14 34 Q14 18 50 18 Q86 18 86 34 L86 46 Z', 'none', O, 3.5),
         note('thân rương'), rect(14, 46, 72, 44, '{A}', 3, O, 3.5), rect(72, 48, 12, 40, '{S}'), line(16, 62, 84, 62, '{S}', 2), line(16, 76, 84, 76, '{S}', 2),
         rect(14, 46, 72, 44, 'none', 3, O, 3.5),
         note('đai'), rect(22, 20, 9, 70, '#facc15', None, O, 2.6), rect(69, 20, 9, 70, '#facc15', None, O, 2.6), rect(11, 43, 78, 7, '#facc15', 2, O, 2.8),
         note('khóa'), rect(42, 41, 16, 17, '#facc15', 2, O, 2.8), circle(50, 47.5, 2.4, O), rect(49, 48, 2, 6, O), '<!--x-->']
add('ruong', 'rương báu', ['rương', 'rương báu', 'hòm', 'hòm báu', 'kho báu', 'chest', 'treasure'], chest, [
    look('nau'),
    look('do'),
    look('tim'),
])

# chìa khóa
KEY_RING = 'M10 50 A18 18 0 1 0 46 50 A18 18 0 1 0 10 50 Z M21 50 A7 7 0 1 1 35 50 A7 7 0 1 1 21 50 Z'
key = ['<g transform="rotate(-25 50 50)">', note('thân chìa'), rect(42, 45, 48, 10, '{A}', 2, O, 3.2),
       note('răng chìa'), rect(70, 54, 7, 12, '{A}', None, O, 3), rect(81, 54, 7, 9, '{A}', None, O, 3), rect(42, 45, 48, 10, '{A}', 2),
       line(46, 48, 86, 48, '{H}', 2),
       note('vòng chìa'), E('path', d=KEY_RING, fill='{A}', fill_rule='evenodd', stroke=O, stroke_width='3.5'),
       path('M33 37 A14 14 0 0 1 42 50', 'none', '{S}', 3), path('M15 44 A12 12 0 0 1 22 36', 'none', '{H}', 3), '</g>', '<!--x-->']
add('chia_khoa', 'chìa khóa', ['chìa khóa', 'chìa khoá', 'chìa', 'key'], key, [
    look('vang'),
    look('bac'),
])

# bình thuốc
FLASK = 'M41 20 L41 40 A28 28 0 1 0 59 40 L59 20 Z'
potion = [note('bình'), path(FLASK, '#a5f3fc'),
          note('nước thuốc'), path('M22.7 58 A28 28 0 1 0 77.3 58 Z', '{A}'), path('M77.3 58 A28 28 0 0 1 50 92 Q70 80 72 58 Z', '{S}'),
          ellipse(50, 58, 27.3, 4, '{H}'),
          circle(40, 72, 3, W), circle(56, 80, 2, W), circle(60, 68, 2.4, W),
          ellipse(32, 50, 3.4, 7, W, rot=25), path(FLASK, 'none', O, 3.5),
          note('nút bần'), rect(38, 10, 24, 12, '#d6a77a', 3, O, 3), line(44, 12, 44, 20, '#a16207', 1.6), '<!--x-->']
add('binh_thuoc', 'bình thuốc', ['bình máu', 'bình thuốc', 'lọ thuốc', 'thuốc', 'bình mana', 'potion', 'mana'], potion, [
    look('do'),
    look('xanh_troi'),
    look('xanh_la'),
    look('tim'),
])

# mây
cloud_c = [(28, 58, 15), (48, 46, 20), (70, 52, 16), (40, 66, 13), (62, 66, 13)]
cloud = [note('mây'), blob(cloud_c, '{A}'), ellipse(60, 70, 18, 5.5, '{S}'), circle(42, 38, 5, '{H}'), '<!--x-->']
add('may', 'đám mây', ['mây', 'đám mây', 'cloud'], cloud, [
    look('trang'),
    look('trang', x=face(55, 8)),
    look('xam'),
])

# mặt trời
rays = '\n'.join(poly([(50 + 30 * math.cos(math.radians(a - 9)), 50 + 30 * math.sin(math.radians(a - 9))),
                       (50 + 46 * math.cos(math.radians(a)), 50 + 46 * math.sin(math.radians(a))),
                       (50 + 30 * math.cos(math.radians(a + 9)), 50 + 30 * math.sin(math.radians(a + 9)))], '{C}', O, 2.8) for a in range(0, 360, 30))
sun = [note('tia nắng'), rays, note('mặt trời'), circle(50, 50, 27, '{A}'), shade(50, 50, 27, 27, -10, 110, 1.2, '{S}'),
       ellipse(39, 37, 6, 3.4, '{H}', rot=-40), circle(50, 50, 27, 'none', O, 3.5), '<!--x-->']
add('mat_troi', 'ông mặt trời', ['mặt trời', 'ông mặt trời', 'sun'], sun, [
    look('vang', C='#f97316', x=face(49, 9)),
    look('vang', C='#f97316'),
])

# mặt trăng
MOON = 'M62 10 A40 40 0 1 0 90 68 A32 32 0 0 1 62 10 Z'
moon = [note('mặt trăng'), path(MOON, '{A}'), path('M90 68 A40 40 0 0 1 22 76 A36 36 0 0 0 82 70 Z', '{S}'),
        circle(30, 42, 5, '{S}'), circle(44, 70, 4, '{S}'), ellipse(32, 26, 6, 3.2, '{H}', rot=-40), path(MOON, 'none', O, 3.5), '<!--x-->']
moon_face = '\n'.join([note('mặt ngủ'), path('M32 52 Q36 56 40 52', 'none', O, 2), path('M48 60 Q52 64 56 60', 'none', O, 2),
                       ellipse(36, 61, 3.6, 2.2, PINK)])
add('mat_trang', 'mặt trăng', ['mặt trăng', 'trăng', 'moon'], moon, [
    look(None, A='#fef08a', S='#facc15', H=W),
    look(None, A='#fef08a', S='#facc15', H=W, x=moon_face),
], follow={'A': 'L', 'S': 'M', 'H': 'L'})

# kim cương
gem = [note('mặt trên'), poly([(34, 18), (66, 18), (58, 36), (42, 36)], '{H}'), poly([(20, 36), (34, 18), (42, 36)], '{A}'),
       poly([(66, 18), (80, 36), (58, 36)], '{S}'),
       note('mặt dưới'), poly([(20, 36), (42, 36), (50, 86)], '{A}'), poly([(42, 36), (58, 36), (50, 86)], '{H}'), poly([(58, 36), (80, 36), (50, 86)], '{S}'),
       path('M20 36 L80 36 M42 36 L50 86 M58 36 L50 86 M34 18 L42 36 M66 18 L58 36', 'none', O, 1.6),
       poly([(20, 36), (34, 18), (66, 18), (80, 36), (50, 86)], 'none', O, 3.5),
       note('lấp lánh'), poly(star(30, 28, 6, 1.6, 4, -90), W), '<!--x-->']
add('kim_cuong', 'viên ngọc', ['kim cương', 'đá quý', 'viên ngọc', 'ngọc', 'pha lê', 'gem', 'diamond', 'crystal', 'ruby'], gem, [
    look('xanh_troi'),
    look('do'),
    look('xanh_la'),
    look('tim'),
])

# vương miện
crown = [note('vương miện'), poly([(16, 66), (13, 28), (32, 48), (50, 20), (68, 48), (87, 28), (84, 66)], '{A}', O, 3.5),
         poly([(50, 20), (68, 48), (87, 28), (84, 66), (70, 66)], '{S}'), poly([(16, 66), (13, 28), (32, 48), (50, 20), (68, 48), (87, 28), (84, 66)], 'none', O, 3.5),
         circle(13, 26, 4.5, '{A}', O, 2.6), circle(50, 18, 5, '{A}', O, 2.6), circle(87, 26, 4.5, '{A}', O, 2.6),
         note('đai'), rect(14, 62, 72, 16, '{A}', 3, O, 3.5), rect(16, 64, 68, 4, '{H}'),
         note('ngọc'), circle(31, 70, 4.5, '#ef4444', O, 2), circle(50, 70, 5, '#38bdf8', O, 2), circle(69, 70, 4.5, '#22c55e', O, 2), '<!--x-->']
add('vuong_mien', 'vương miện', ['vương miện', 'crown'], crown, [
    look('vang'),
    look('bac'),
])

# lửa
FLAME = 'M50 5 C60 24 82 34 81 60 C80 81 66 95 50 95 C34 95 19 81 19 61 C19 46 29 38 32 25 C38 35 41 41 44 45 C44 30 46 18 50 5 Z'
fire = [note('lửa ngoài'), path(FLAME, '{C}'), note('lửa giữa'), path('M50 32 C58 46 70 54 69 69 C68 82 60 89 50 89 C40 89 31 82 31 70 C31 61 37 55 39 47 C43 54 45 57 47 59 C47 50 48 42 50 32 Z', '{A}'),
        note('lõi'), path('M50 58 C55 66 60 70 59 77 C58 83 54 85 50 85 C46 85 42 83 42 77 C42 72 46 68 50 58 Z', '{H}'), path(FLAME, 'none', O, 3.5), '<!--x-->']
add('lua', 'ngọn lửa', ['lửa', 'ngọn lửa', 'đám cháy', 'fire', 'flame'], fire, [
    look('vang', C='#f97316'),
    look('xanh_troi', C='#1d4ed8'),
    look('tim', C='#1e3a8a'),
], follow={'A': 'M', 'C': 'D', 'H': 'L'})

# xe ô tô (nhìn ngang, quay phải)
CAR = 'M7 66 Q7 53 18 52 L82 52 Q93 53 93 66 L93 74 Q93 79 88 79 L12 79 Q7 79 7 74 Z'
car = [note('nóc xe'), path('M23 53 L32 32 Q34 28 40 28 L62 28 Q66 28 69 32 L79 53 Z', '{A}', O, 3.5),
       note('cửa kính'), poly([(30, 51), (36, 34), (48, 34), (48, 51)], '#a5f3fc', O, 2.6), poly([(52, 34), (64, 34), (71, 51), (52, 51)], '#a5f3fc', O, 2.6),
       note('thân xe'), path(CAR, '{A}'), rect(9, 70, 82, 7, '{S}'), line(12, 58, 86, 58, '{H}', 2.6), path(CAR, 'none', O, 3.5),
       note('đèn'), ellipse(89, 62, 2.6, 3.8, '#facc15', O, 1.6), rect(8, 60, 4, 6, '#ef4444', None, O, 1.4),
       note('bánh xe'), circle(28, 79, 11, '#1f2937', O, 3.5), circle(28, 79, 4.5, '#94a3b8', O, 2), circle(72, 79, 11, '#1f2937', O, 3.5),
       circle(72, 79, 4.5, '#94a3b8', O, 2), '<!--x-->']
add('xe', 'chiếc ô tô', ['ô tô', 'xe hơi', 'xe ô tô', 'xe con', 'xe đua', 'xe', 'car', 'oto'], car, [
    look('do'),
    look('xanh_troi'),
    look('vang'),
    look('xanh_la'),
], weak=True)

# bụi cây
bush_c = [(25, 66, 15), (43, 55, 19), (63, 56, 18), (78, 69, 13), (50, 72, 17)]
bush = [note('bụi cây'), blob(bush_c, '{A}'), ellipse(58, 80, 22, 6, '{S}'), circle(38, 48, 5, '{H}'), circle(62, 49, 4, '{H}'), '<!--x-->']
berries = note('quả mọng') + '\n' + '\n'.join(circle(x, y, 3.6, '#ef4444', O, 1.8) for x, y in ((34, 62), (52, 58), (66, 66), (44, 74), (74, 60)))
add('bui_cay', 'bụi cây', ['bụi cây', 'bụi cỏ', 'bụi rậm', 'bụi', 'bush'], bush, [
    look('xanh_la'),
    look('xanh_la', x=berries),
])

# cà rốt
carrot = [note('lá'), path('M46 26 Q34 10 38 4 Q46 12 50 24 Z', '#22c55e', O, 2.6), path('M50 24 Q50 6 56 2 Q60 14 54 26 Z', '#15803d', O, 2.6),
          path('M54 26 Q64 12 70 14 Q66 24 56 30 Z', '#22c55e', O, 2.6),
          note('củ'), path('M36 30 Q50 22 64 30 Q66 40 52 94 Q48 96 47 92 Q34 40 36 30 Z', '{A}'), path('M64 30 Q66 40 52 94 Q56 60 56 30 Z', '{S}'),
          line(42, 44, 48, 44, '{S}', 2), line(52, 58, 57, 58, '{S}', 2), line(45, 70, 50, 70, '{S}', 2),
          path('M36 30 Q50 22 64 30 Q66 40 52 94 Q48 96 47 92 Q34 40 36 30 Z', 'none', O, 3.5), '<!--x-->']
add('ca_rot', 'củ cà rốt', ['cà rốt', 'củ cà rốt', 'carrot'], carrot, [look('cam')])

# dâu tây
BERRY = 'M50 92 C34 84 18 64 20 44 C22 30 36 26 50 32 C64 26 78 30 80 44 C82 64 66 84 50 92 Z'
seeds = '\n'.join(ellipse(x, y, 1.4, 2.2, '#fef08a') for x, y in ((34, 46), (50, 44), (66, 46), (40, 58), (58, 58), (48, 70), (34, 66), (64, 68), (50, 82)))
straw = [note('quả dâu'), path(BERRY, '{A}'), path('M80 44 C82 64 66 84 50 92 C62 78 72 62 70 44 Z', '{S}'), ellipse(32, 42, 4, 6, '{H}', rot=30),
         note('hạt'), seeds, path(BERRY, 'none', O, 3.5),
         note('lá'), poly(star(50, 30, 16, 6, 5, -90), '#22c55e', O, 2.6), tube('M50 22 Q52 12 56 8', '#15803d', 2.4, 1.6), '<!--x-->']
add('dau_tay', 'quả dâu tây', ['dâu tây', 'quả dâu', 'dâu', 'strawberry'], straw, [look('do')])

# ---------------------------------------------------------------- characters
SLIME = 'M14 86 Q8 62 24 46 Q36 28 50 27 Q64 28 76 46 Q92 62 86 86 Q50 94 14 86 Z'
slime = [note('slime'), path(SLIME, '{A}'), path('M86 86 Q92 62 76 46 Q84 64 78 84 Q50 92 20 87 Q50 94 86 86 Z', '{S}'),
         ellipse(34, 46, 7, 4, '{H}', rot=-40), circle(27, 58, 2.4, '{H}'), path(SLIME, 'none', O, 3.5),
         cheeks(70, 17), eyes(62, 10, 4.6, 6), note('miệng'), path('M45 72 Q50 77 55 72', 'none', O, 2), '<!--x-->']
add('slime', 'quái slime', ['slime', 'quái vật', 'con quái', 'quái', 'monster'], slime, [
    look('xanh_la'),
    look('xanh_troi'),
    look('hong'),
    look('tim'),
])

GHOST = 'M20 90 L20 44 Q20 12 50 12 Q80 12 80 44 L80 90 L70 82 L60 90 L50 82 L40 90 L30 82 Z'
ghost = [note('tay'), ellipse(15, 56, 5.5, 9, '{A}', O, 3, 40), ellipse(85, 56, 5.5, 9, '{A}', O, 3, -40),
         note('con ma'), path(GHOST, '{A}'), path('M80 44 L80 90 L70 82 L66 85 Q72 66 66 22 Q80 30 80 44 Z', '{S}'), ellipse(33, 28, 6, 3.4, '{H}', rot=-40),
         path(GHOST, 'none', O, 3.5),
         cheeks(54, 15), eyes(45, 9.5, 4.4, 6, ring=False), note('miệng'), ellipse(50, 58, 3.4, 4.2, O), '<!--x-->']
add('ma', 'con ma', ['con ma', 'hồn ma', 'bóng ma', 'ma', 'ghost'], ghost, [
    look('trang', S='#e5e7eb'),
    look('xanh_troi', A='#a5f3fc', S='#38bdf8', H=W),
    look('tim', A='#f9a8d4', S='#f472b6', H=W),
])

robot = [note('ăng-ten'), line(50, 18, 50, 9, O, 2.6), circle(50, 7, 4, '#ef4444', O, 2),
         note('tai'), rect(21, 27, 8, 14, '{S}', 2, O, 2.8), rect(71, 27, 8, 14, '{S}', 2, O, 2.8),
         note('tay'), rect(17, 54, 11, 24, '{S}', 4, O, 3), rect(72, 54, 11, 24, '{S}', 4, O, 3),
         note('chân'), rect(36, 80, 11, 14, '{S}', 2, O, 3), rect(53, 80, 11, 14, '{S}', 2, O, 3),
         note('thân'), rect(29, 51, 42, 32, '{A}', 5, O, 3.5), rect(39, 58, 22, 15, '#1f2937', 2, O, 2),
         circle(44, 65.5, 2.6, '#ef4444'), circle(50, 65.5, 2.6, '#facc15'), circle(56, 65.5, 2.6, '#22c55e'),
         note('đầu'), rect(27, 17, 46, 34, '{A}', 7, O, 3.5), rect(31, 20, 12, 4, '{H}', 2),
         note('mắt'), circle(40, 32, 6.5, '#38bdf8', O, 2.6), circle(60, 32, 6.5, '#38bdf8', O, 2.6), circle(38.4, 30.2, 2, W), circle(58.4, 30.2, 2, W),
         note('miệng'), rect(40, 41, 20, 5, W, 1.5, O, 2), line(45, 41, 45, 46, O, 1.4), line(50, 41, 50, 46, O, 1.4), line(55, 41, 55, 46, O, 1.4),
         '<!--x-->']
add('robot', 'chú robot', ['robot', 'rô bốt', 'rôbốt', 'người máy'], robot, [
    look('bac'),
    look('xanh_troi'),
    look('vang'),
    look('do'),
])

snowman = [note('thân dưới'), circle(50, 74, 22, '{A}', O, 3.5), circle(43, 66, 3, '{S}'),
           note('đầu'), circle(50, 36, 17, '{A}', O, 3.5),
           note('mũ'), rect(34, 6, 32, 18, '#1f2937', 2, O, 3), rect(28, 21, 44, 6, '#1f2937', 2, O, 3), rect(34, 16, 32, 4, '{C}'),
           note('khăn quàng'), tube('M34 50 Q50 58 66 50', '{C}', 6, 2.4), path('M60 54 L66 70 L58 70 L55 56 Z', '{C}', O, 2.4),
           note('nút áo'), circle(50, 68, 2.8, O), circle(50, 78, 2.8, O),
           note('tay'), path('M30 66 L14 54 M20 58 L16 50', 'none', '#78350f', 2.6), path('M70 66 L86 54 M80 58 L84 50', 'none', '#78350f', 2.6),
           eyes(34, 6, 2.8, 3.6, ring=False), note('mũi cà rốt'), poly([(48, 38), (48, 43), (60, 41)], '#f97316', O, 1.6),
           cheeks(42, 10), '<!--x-->']
add('nguoi_tuyet', 'người tuyết', ['người tuyết', 'snowman'], snowman, [
    look('trang', S='#e5e7eb', C='#ef4444'),
    look('trang', S='#e5e7eb', C='#38bdf8'),
], follow={'A': 'M', 'S': 'D'})


# ---------------------------------------------------------------- output
def kotlin_string(s):
    assert '"""' not in s and '$' not in s
    return '"""' + s + '"""'


def write_kotlin(path_):
    lines = ['package com.example.aioffline', '',
             '// Sinh bởi tools/mau-ve/gen_mau.py (A05.45). Đừng sửa tay: sửa tệp đó rồi chạy lại.', '',
             'internal object MauVeData {',
             '    /** Họ màu: sáng, chính, tối, rất tối. */',
             '    val FAMILIES: Map<String, List<String>> = mapOf(']
    lines += ['        "%s" to listOf(%s),' % (k, ', '.join('"%s"' % c for c in v)) for k, v in FAMILIES.items()]
    lines += ['    )', '    val COLOR_WORDS: List<Pair<String, String>> = listOf(']
    lines += ['        "%s" to "%s",' % (w, f) for w, f in COLOR_WORDS]
    lines += ['    )', '    val DARK: Set<String> = setOf(%s)' % ', '.join('"%s"' % d for d in sorted(DARK)), '',
              '    val ALL: List<MauVe.Mau> = listOf(']
    for t in T:
        looks = []
        for lk in t['looks']:
            roles = ', '.join("'%s' to \"%s\"" % (k, v) for k, v in lk.items() if k != 'x')
            extra = lk.get('x', '')
            looks.append('MauVe.Look(mapOf(%s)%s)' % (roles, (', ' + kotlin_string(extra)) if extra else ''))
        follow = ', '.join("'%s' to %d" % (k, 'LMDX'.index(v)) for k, v in t['follow'].items())
        lines.append('        MauVe.Mau(')
        lines.append('            "%s", "%s", listOf(%s),' % (t['key'], t['note'], ', '.join('"%s"' % w for w in t['words'])))
        lines.append('            ' + kotlin_string(t['svg']) + ',')
        lines.append('            listOf(\n                ' + ',\n                '.join(looks) + '\n            ),')
        lines.append('            mapOf(%s)%s' % (follow, ', weak = true' if t['weak'] else ''))
        lines.append('        ),')
    lines += ['    )', '}', '']
    open(path_, 'w').write('\n'.join(lines))


def colored(t, lk):
    s = t['svg']
    extra = lk.get('x', '')
    s = s.replace('<!--x-->', extra)
    roles = dict(lk)
    roles.setdefault('K', roles.get('A', '#000000'))
    for k in 'KASHBCD':
        if k in roles:
            s = s.replace('{%s}' % k, roles[k])
    return s


def write_preview(out_dir):
    cells = []
    for t in T:
        for i, lk in enumerate(t['looks']):
            s = colored(t, lk)
            assert '{' not in s, (t['key'], i, s[s.index('{') - 40:s.index('{') + 10])
            crisp = s.replace('<svg ', '<svg shape-rendering="crispEdges" ', 1)
            cells.append('<div><canvas width=100 height=100 data-svg="%s"></canvas><p>%s %d</p></div>' % (crisp.replace('"', '&quot;'), t['key'], i))
    html = ('<html><body style="background:#1f2937;margin:0;display:flex;flex-wrap:wrap;gap:6px;padding:6px;font:12px sans-serif;color:#fff">'
            + ''.join(cells) +
            '<style>p{margin:2px}canvas{width:200px;height:200px;image-rendering:pixelated;background:#111827}</style><script>'
            "const all=[...document.querySelectorAll('canvas')];let k=0;all.forEach(c=>{const img=new Image();"
            "img.onload=()=>{c.getContext('2d').drawImage(img,0,0,100,100);k++;if(k==all.length)document.title='done'};"
            "img.onerror=()=>{c.style.outline='4px solid red';k++;if(k==all.length)document.title='done'};"
            "img.src='data:image/svg+xml;charset=utf-8,'+encodeURIComponent(c.dataset.svg)});</script></body></html>")
    open(os.path.join(out_dir, 'preview.html'), 'w').write(html)


if __name__ == '__main__':
    here = os.path.dirname(os.path.abspath(__file__))
    root = os.path.dirname(os.path.dirname(here))
    write_kotlin(os.path.join(root, 'app/src/main/java/com/example/aioffline/MauVeData.kt'))
    if len(sys.argv) > 1:
        os.makedirs(sys.argv[1], exist_ok=True)
        write_preview(sys.argv[1])
    print(len(T), 'mẫu,', sum(len(t['looks']) for t in T), 'kiểu,', sum(len(t['svg']) for t in T), 'ký tự')
