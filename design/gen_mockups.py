import math, json, os

OUT = '/home/claude/canvas/project'
os.makedirs(OUT, exist_ok=True)
A_TOK = '§A§'          # replaced by {{accent}}


def fm(x):
    s = f"{x:.2f}".rstrip('0').rstrip('.')
    return '0' if s in ('-0', '') else s


def P(cx, cy, r, deg):
    a = math.radians(deg)
    return cx + r * math.cos(a), cy + r * math.sin(a)


def arc(cx, cy, r, a0, a1):
    x0, y0 = P(cx, cy, r, a0)
    x1, y1 = P(cx, cy, r, a1)
    large = 1 if (a1 - a0) > 180 else 0
    return f"M{fm(x0)} {fm(y0)}A{fm(r)} {fm(r)} 0 {large} 1 {fm(x1)} {fm(y1)}"


def ln(cx, cy, r0, r1, deg, stroke, w, cap='round'):
    x0, y0 = P(cx, cy, r0, deg)
    x1, y1 = P(cx, cy, r1, deg)
    return (f'<line x1="{fm(x0)}" y1="{fm(y0)}" x2="{fm(x1)}" y2="{fm(y1)}" '
            f'stroke="{stroke}" stroke-width="{w}" stroke-linecap="{cap}"></line>')


def N(s):
    """isolate numbers that carry neutral symbols (°, %, ±) so RTL doesn't flip them"""
    return f'<span dir="ltr">{s}</span>'


# ---------------------------------------------------------------- icons
IC = {
    'map': '<path d="M9 4 3 6.5v13.5l6-2.5 6 2.5 6-2.5V4l-6 2.5L9 4z"></path><path d="M9 4v13.5M15 6.5V20"></path>',
    'carplay': '<rect x="7.5" y="2.5" width="9" height="19" rx="2.5"></rect><path d="M11 18.5h2"></path><path d="M4 9a6 6 0 0 0 0 6M20 9a6 6 0 0 1 0 6"></path>',
    'phone': '<path d="M5.5 3.5h3l1.8 4.5-2.3 1.5a11 11 0 0 0 6.5 6.5l1.5-2.3 4.5 1.8v3a2 2 0 0 1-2 2A16.5 16.5 0 0 1 3.5 5.5a2 2 0 0 1 2-2z"></path>',
    'music': '<path d="M9 18V5.5l11-2V16"></path><circle cx="6.5" cy="18" r="2.5"></circle><circle cx="17.5" cy="16" r="2.5"></circle>',
    'apps': '<rect x="4" y="4" width="6.5" height="6.5" rx="1.8"></rect><rect x="13.5" y="4" width="6.5" height="6.5" rx="1.8"></rect><rect x="4" y="13.5" width="6.5" height="6.5" rx="1.8"></rect><rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.8"></rect>',
    'settings': '<path d="M4 7h9M17.5 7H20M4 17h2.5M11 17h9"></path><circle cx="15.2" cy="7" r="2.3"></circle><circle cx="8.8" cy="17" r="2.3"></circle>',
    'gps': '<circle cx="12" cy="12" r="6.5"></circle><circle cx="12" cy="12" r="2"></circle><path d="M12 2v3M12 19v3M2 12h3M19 12h3"></path>',
    'bt': '<path d="M7 7.5l10 9-5 4.5v-18l5 4.5-10 9"></path>',
    'moon': '<path d="M19.5 14.5A8 8 0 1 1 9.5 4.5a6.5 6.5 0 0 0 10 10z"></path>',
    'up': '<path d="M12 19V5M6 11l6-6 6 6"></path>',
    'search': '<circle cx="11" cy="11" r="6.5"></circle><path d="M16 16l4.5 4.5"></path>',
    'turn': '<path d="M7 21V12.5A4.5 4.5 0 0 1 11.5 8H19"></path><path d="M15 4l4 4-4 4"></path>',
    'reset': '<path d="M4.5 12a7.5 7.5 0 1 0 2.3-5.4"></path><path d="M4.5 4.5V9H9"></path>',
    'plus': '<path d="M12 5v14M5 12h14"></path>',
    'minus': '<path d="M5 12h14"></path>',
    'expand': '<path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"></path>',
    'nav': '<path d="M12 3l6.5 17-6.5-4-6.5 4z"></path>',
    'mic': '<rect x="9" y="3" width="6" height="11" rx="3"></rect><path d="M5.5 11a6.5 6.5 0 0 0 13 0M12 17.5V21"></path>',
}


def icon(name, size=24, color='#E6E8EC', sw=1.8, fill='none', style=''):
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="{fill}" stroke="{color}" '
            f'stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" '
            f'style="flex-shrink:0;display:block;{style}">{IC[name]}</svg>')


def ic_play(size, color):
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" aria-hidden="true" style="display:block">'
            f'<rect x="6.5" y="5" width="3.8" height="14" rx="1.2" fill="{color}"></rect>'
            f'<rect x="13.7" y="5" width="3.8" height="14" rx="1.2" fill="{color}"></rect></svg>')


def ic_skip(size, color, fwd=True):
    d = ('<path d="M6.5 6.5 15 12l-8.5 5.5z"></path><path d="M18 6v12"></path>' if fwd else
         '<path d="M17.5 6.5 9 12l8.5 5.5z"></path><path d="M6 6v12"></path>')
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="{color}" stroke="{color}" '
            f'stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round" aria-hidden="true" style="display:block">{d}</svg>')


def kaaba(size, gold, dark):
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 14 14" aria-hidden="true" style="display:block;flex-shrink:0">'
            f'<rect x="1.5" y="1.5" width="11" height="11" rx="2" fill="{dark}" stroke="{gold}" stroke-width="1.4"></rect>'
            f'<path d="M1.5 5.2h11" stroke="{gold}" stroke-width="1.6"></path></svg>')


def limit_sign(size, num_font):
    bw = max(3, round(size * 0.1))
    fs = round(size * 0.38)
    return (f'<div aria-hidden="true" style="width:{size}px;height:{size}px;box-sizing:border-box;border-radius:50%;'
            f'background:#FFFFFF;border:{bw}px solid #E5484D;color:#111111;display:flex;align-items:center;'
            f'justify-content:center;font-family:{num_font};font-weight:700;font-size:{fs}px;line-height:1;flex-shrink:0">120</div>')


# ---------------------------------------------------------------- copy
T = {
    'ar': dict(
        lang='ar', dir='rtl', time='6:12', ampm='م', date='الثلاثاء 17 نوفمبر', hijri='7 جمادى الآخرة 1448هـ',
        date_short='الثلاثاء 17 نوفمبر · 7 جمادى الآخرة',
        prayer='العشاء 6:34 م', prayer_in='بعد 22 د', sats='12 قمر · دقة 3 م',
        heading='الاتجاه', nw='شمال غربي', qibla='القبلة', qibla_rel='68° إلى يسارك',
        alt='الارتفاع', m='م', asl='فوق سطح البحر', grade='الميل',
        g='قوة التسارع', long='طولي', lat='جانبي', gpeak='الأقصى', trip='الرحلة', dist='المسافة',
        dur='المدة', avg='المتوسط', top='الأعلى', km='كم', kmh='كم/س', reset='تصفير',
        odo='عداد المسافات', limit='حد السرعة', speed='السرعة', lo='أدنى', hi='أعلى',
        track='اسم المقطع', artist='اسم الفنان · بلوتوث',
        apps=[('map', 'الخرائط'), ('carplay', 'CarPlay'), ('phone', 'الهاتف'), ('music', 'الموسيقى'),
              ('apps', 'التطبيقات'), ('settings', 'الإعدادات')],
        cardinals=['ش', 'ق', 'ج', 'غ'],
        turn='انعطف يمينًا', dist_turn='300 م', then='ثم استمر 2.4 كم', eta='الوصول 6:38 م', eta2='26 د · 18 كم',
        end='إنهاء', whereto='إلى أين؟', brake='فرملة', accel='تسارع',
        prev='المقطع السابق', play='تشغيل أو إيقاف', next='المقطع التالي', lang_label='اللغة',
        source='مصدر النافذة', full='ملء الشاشة', zin='تكبير', zout='تصغير', map_label='خريطة',
        speed_aria='السرعة 87 كم/س', g_aria='التسارع الطولي 0.32G', compass_aria='البوصلة: شمال غربي 312°، القبلة 244°',
        gm_aria='قوة التسارع 0.37G', elev_aria='الارتفاع خلال الرحلة', voice='بحث صوتي'),
    'en': dict(
        lang='en', dir='ltr', time='6:12', ampm='PM', date='Tue, Nov 17', hijri='7 Jumada II 1448 AH',
        date_short='Tue, Nov 17 · 7 Jumada II',
        prayer='Isha 6:34 PM', prayer_in='in 22 min', sats='12 sats · ±3 m',
        heading='Heading', nw='Northwest', qibla='Qibla', qibla_rel='68° to your left',
        alt='Altitude', m='m', asl='above sea level', grade='Grade',
        g='G-force', long='Long.', lat='Lat.', gpeak='Peak', trip='Trip', dist='Distance',
        dur='Time', avg='Average', top='Top', km='km', kmh='km/h', reset='Reset',
        odo='Odometer', limit='Limit', speed='Speed', lo='Low', hi='High',
        track='Track title', artist='Artist · Bluetooth',
        apps=[('map', 'Maps'), ('carplay', 'CarPlay'), ('phone', 'Phone'), ('music', 'Music'),
              ('apps', 'Apps'), ('settings', 'Settings')],
        cardinals=['N', 'E', 'S', 'W'],
        turn='Turn right', dist_turn='300 m', then='then continue 2.4 km', eta='Arrive 6:38 PM', eta2='26 min · 18 km',
        end='End', whereto='Where to?', brake='Brake', accel='Accel',
        prev='Previous track', play='Play or pause', next='Next track', lang_label='Language',
        source='Window source', full='Full screen', zin='Zoom in', zout='Zoom out', map_label='Map',
        speed_aria='Speed 87 km/h', g_aria='Longitudinal acceleration 0.32 G', compass_aria='Compass: northwest 312°, Qibla 244°',
        gm_aria='G-force 0.37 G', elev_aria='Elevation during the trip', voice='Voice search'),
}

# ---------------------------------------------------------------- themes
TH_A = dict(bg='#0C0D10', card='#14161A', inset='#101215', border='#23262C', line='#23262C', chip='#15171B',
            text='#F2F3F5', text2='#C9CED6', muted='#9AA0A9', dim='#5A606A', track='#1C1F25', ring='#17191D',
            tick_on='#E6E8EC', tick_on_minor='#9AA0A9', tick_off_major='#5A606A', tick_off='#2E3238',
            gold='#E8C872', on_acc='#0B0D10',
            font="'IBM Plex Sans Arabic',sans-serif", font_name='IBM Plex Sans Arabic',
            num="'Saira Condensed',sans-serif", num_name='Saira Condensed',
            fonts='family=IBM+Plex+Sans+Arabic:wght@300;400;500;600;700&amp;family=Saira+Condensed:wght@400;500;600;700',
            accent='#FF7A1A', accents=['#FF7A1A', '#FF3B3B', '#3DA5FF', '#2FD9A0'])

TH_B = dict(bg='#07090C', card='#0E1217', inset='#0A0D11', border='#1A2027', line='#1A2027', chip='#0E1217',
            text='#EEF2F6', text2='#C3CBD4', muted='#8A94A0', dim='#4A5561', seg_off='#18202A', ring='#121821',
            gold='#E8C872', on_acc='#06090D', glass='rgba(7,10,14,0.9)',
            font="'Readex Pro',sans-serif", font_name='Readex Pro',
            num="'Readex Pro',sans-serif", num_name='Readex Pro',
            fonts='family=Readex+Pro:wght@200;300;400;500;600;700',
            accent='#3DA5FF', accents=['#3DA5FF', '#8B7CFF', '#2FD9A0', '#FF7A1A'])

TH_C = dict(bg='#000000', card='#0B0B0B', inset='#080808', border='#1E1E1E', line='#1E1E1E', chip='#0B0B0B',
            text='#F4F1EC', text2='#CFCAC2', muted='#8F8B85', dim='#4A4744',
            gold='#E8C872', on_acc='#0B0B0B', glass='rgba(0,0,0,0.8)',
            font="'Tajawal',sans-serif", font_name='Tajawal',
            num="'Outfit',sans-serif", num_name='Outfit',
            fonts='family=Tajawal:wght@300;400;500;700&amp;family=Outfit:wght@200;300;400;500',
            accent='#E2C08D', accents=['#E2C08D', '#F4F1EC', '#5BD6E0', '#C8F560'])

TH_D = dict(TH_A)
TH_D.update(accent='#2FD9A0', accents=['#2FD9A0', '#3DA5FF', '#FF7A1A', '#E8C872'], glass='rgba(11,13,16,0.9)')

MAP_DARK = dict(bg='#0E1318', minor='#18212A', casing='#0A0E12', major='#24303B', park='#0F1C17', water='#0C1724')
MAP_BLACK = dict(bg='#0A0A0A', minor='#171717', casing='#050505', major='#222222', park='#0E120F', water='#0B0E12')


# ---------------------------------------------------------------- shared pieces
def lang_toggle(L, th):
    ar = L['lang'] == 'ar'

    def b(label, active, aria, lang):
        st = (f"background:{A_TOK};color:{th['on_acc']};" if active else f"background:transparent;color:{th['muted']};")
        return (f'<button type="button" lang="{lang}" aria-pressed="{"true" if active else "false"}" aria-label="{aria}" '
                f'style="{st}border:0;border-radius:999px;height:40px;min-width:50px;padding:0 14px;font-size:15px;font-weight:600">{label}</button>')
    return (f'<div role="group" aria-label="{L["lang_label"]}" style="display:flex;gap:2px;padding:3px;border-radius:999px;'
            f'background:{th["chip"]};border:1px solid {th["border"]}">{b("ع", ar, "العربية", "ar")}{b("EN", not ar, "English", "en")}</div>')


def prayer_chip(L, th, pad='9px 16px', fs=15):
    return (f'<div style="display:flex;align-items:center;gap:10px;padding:{pad};border-radius:999px;background:{th["chip"]};'
            f'border:1px solid {th["border"]}">{icon("moon", 18, A_TOK)}<span style="font-size:{fs}px;color:{th["text"]}">{L["prayer"]}</span>'
            f'<span style="width:4px;height:4px;border-radius:2px;background:{th["dim"]}"></span>'
            f'<span style="font-size:{fs}px;color:{th["muted"]}">{L["prayer_in"]}</span></div>')


def topbar(L, th, clock=40, clock_w=600, prayer=True, height=52):
    mid = prayer_chip(L, th) if prayer else ''
    return f'''<div style="display:flex;align-items:center;justify-content:space-between;height:{height}px;flex-shrink:0">
<div style="display:flex;align-items:center;gap:16px">
<div style="display:flex;align-items:baseline;gap:6px"><span style="font-family:{th['num']};font-weight:{clock_w};font-size:{clock}px;line-height:1;color:{th['text']}">{L['time']}</span><span style="font-size:16px;color:{th['muted']}">{L['ampm']}</span></div>
<div style="width:1px;height:34px;background:{th['line']}"></div>
<div style="display:flex;flex-direction:column;gap:2px"><span style="font-size:15px;color:{th['text']}">{L['date']}</span><span style="font-size:13px;color:{th['muted']}">{L['hijri']}</span></div>
</div>
{mid}
<div style="display:flex;align-items:center;gap:16px">
<div style="display:flex;align-items:center;gap:8px">{icon('gps', 18, th['muted'])}<span style="font-size:14px;color:{th['muted']}">{L['sats']}</span></div>
{icon('bt', 18, th['muted'])}
{lang_toggle(L, th)}
</div>
</div>'''


def media_controls(L, th, play=56, skip=44, isz=22):
    return f'''<div style="display:flex;align-items:center;gap:6px;direction:ltr;flex-shrink:0">
<button type="button" aria-label="{L['prev']}" style="width:{skip}px;height:{skip}px;border-radius:50%;border:0;background:transparent;display:flex;align-items:center;justify-content:center;padding:0">{ic_skip(isz, th['text'], False)}</button>
<button type="button" aria-label="{L['play']}" style="width:{play}px;height:{play}px;border-radius:50%;border:0;background:{A_TOK};display:flex;align-items:center;justify-content:center;padding:0">{ic_play(isz + 2, th['on_acc'])}</button>
<button type="button" aria-label="{L['next']}" style="width:{skip}px;height:{skip}px;border-radius:50%;border:0;background:transparent;display:flex;align-items:center;justify-content:center;padding:0">{ic_skip(isz, th['text'], True)}</button>
</div>'''


def progress(th, pct=38, h=4, track=None):
    track = track or th['line']
    return (f'<div style="display:flex;height:{h}px;border-radius:{h}px;background:{track};overflow:hidden">'
            f'<div style="width:{pct}%;height:{h}px;border-radius:{h}px;background:{A_TOK}"></div></div>')


def art(th, size, radius, bg):
    return (f'<div aria-hidden="true" style="width:{size}px;height:{size}px;border-radius:{radius}px;background:{bg};'
            f'display:flex;align-items:center;justify-content:center;flex-shrink:0">{icon("music", round(size * 0.36), th["muted"])}</div>')


def app_btn(th, ic, label, h, radius, isz=30, fs=14, bg=None):
    bg = bg or th['card']
    return (f'<button type="button" style="height:{h}px;border-radius:{radius}px;background:{bg};border:1px solid {th["border"]};'
            f'display:flex;flex-direction:column;align-items:center;justify-content:center;gap:8px;padding:0;color:{th["text"]}">'
            f'{icon(ic, isz, th["text"])}<span style="font-size:{fs}px;color:{th["text2"]}">{label}</span></button>')


def label(txt, th, fs=14):
    return f'<span style="font-size:{fs}px;color:{th["muted"]}">{txt}</span>'


# ---------------------------------------------------------------- gauges
def gauge_sport(L, th, value=87, vmax=240, limit=120, bottom=True):
    """270° arc speedometer drawn on a 460x430 box; overlay text in HTML."""
    W, H, cx, cy, R = 460, 430, 230, 222, 196
    a0, sweep = 135, 270
    def ang(v): return a0 + sweep * v / vmax
    p = [f'<circle cx="{cx}" cy="{cy}" r="214" fill="none" stroke="{th["ring"]}" stroke-width="1"></circle>',
         f'<circle cx="{cx}" cy="{cy}" r="118" fill="none" stroke="{th["ring"]}" stroke-width="1"></circle>',
         f'<path d="{arc(cx, cy, R, a0, a0 + sweep)}" fill="none" stroke="{th["track"]}" stroke-width="12" stroke-linecap="round"></path>',
         f'<path d="{arc(cx, cy, R, a0, ang(value))}" fill="none" stroke="{A_TOK}" stroke-width="12" stroke-linecap="round"></path>']
    for v in range(0, vmax + 1, 5):
        a = ang(v)
        on = v <= value
        if v % 20 == 0:
            p.append(ln(cx, cy, 170, 183, a, th['tick_on'] if on else th['tick_off_major'], 2.5))
            x, y = P(cx, cy, 150, a)
            p.append(f'<text x="{fm(x)}" y="{fm(y)}" text-anchor="middle" dominant-baseline="central" '
                     f'font-family="{th["num_name"]}" font-size="18" font-weight="500" fill="{th["text"] if on else th["muted"]}">{v}</text>')
        else:
            p.append(ln(cx, cy, 176, 183, a, th['tick_on_minor'] if on else th['tick_off'], 1.5))
    p.append(ln(cx, cy, 206, 218, ang(limit), th['text'], 3))
    p.append(ln(cx, cy, 183, 209, ang(value), '#FFFFFF', 4))
    svg = (f'<svg width="{W}" height="{H}" viewBox="0 0 {W} {H}" role="img" aria-label="{L["speed_aria"]}" '
           f'style="position:absolute;top:0;left:0;direction:ltr;display:block">{"".join(p)}</svg>')
    center = (f'<div aria-hidden="true" style="position:absolute;top:136px;left:0;right:0;display:flex;flex-direction:column;align-items:center;gap:2px">'
              f'<span style="font-family:{th["num"]};font-weight:600;font-size:136px;line-height:1;color:{th["text"]};letter-spacing:-2px">{value}</span>'
              f'<span style="font-size:18px;color:{th["muted"]}">{L["kmh"]}</span></div>')
    bot = ''
    if bottom:
        bot = (f'<div style="position:absolute;top:352px;left:0;right:0;display:flex;justify-content:center">'
               f'<div style="display:flex;align-items:center;gap:12px">{limit_sign(46, th["num"])}'
               f'<div style="display:flex;flex-direction:column;gap:2px"><span style="font-size:12px;color:{th["muted"]}">{L["odo"]}</span>'
               f'<span style="font-size:17px;color:{th["text"]}"><span style="font-family:{th["num"]};font-weight:600;font-size:20px">12,480</span> {L["km"]}</span></div></div></div>')
    return f'<div style="position:relative;width:{W}px;height:{H}px;flex-shrink:0">{svg}{center}{bot}</div>'


def gauge_seg(aria, th, vmin, vmax, lo, hi, step, labels, size=370, mark_zero=False, end_labels=None):
    c = size / 2
    a0, sweep = 150, 240
    def ang(v): return a0 + sweep * (v - vmin) / (vmax - vmin)
    p = [f'<circle cx="{fm(c)}" cy="{fm(c)}" r="{fm(c - 6)}" fill="none" stroke="{th["ring"]}" stroke-width="1"></circle>',
         f'<path d="{arc(c, c, 106, a0, a0 + sweep)}" fill="none" stroke="{th["ring"]}" stroke-width="1"></path>']
    n = round((vmax - vmin) / step)
    for i in range(n + 1):
        v = vmin + i * step
        on = lo - 1e-9 <= v <= hi + 1e-9
        col = A_TOK if on else th['seg_off']
        if mark_zero and abs(v) < 1e-9:
            col = th['text']
        p.append(ln(c, c, 148, 168, ang(v), col, 3))
    for v, txt in labels:
        x, y = P(c, c, 128, ang(v))
        p.append(f'<text x="{fm(x)}" y="{fm(y)}" text-anchor="middle" dominant-baseline="central" '
                 f'font-family="{th["num_name"]}" font-size="14" font-weight="400" fill="{th["muted"]}">{txt}</text>')
    if end_labels:
        for v, txt in end_labels:
            x, y = P(c, c, 160, ang(v))
            p.append(f'<text x="{fm(x)}" y="{fm(y + 28)}" text-anchor="middle" font-family="{th["font_name"]}" '
                     f'font-size="13" fill="{th["muted"]}">{txt}</text>')
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 {size} {size}" role="img" aria-label="{aria}" '
            f'style="position:absolute;top:0;left:0;direction:ltr;display:block">{"".join(p)}</svg>')


def compass(L, th, size=136, heading=312, qibla=244):
    c = size / 2
    r = c - 6
    p = [f'<circle cx="{fm(c)}" cy="{fm(c)}" r="{fm(r)}" fill="{th["inset"]}" stroke="{th["border"]}" stroke-width="1.5"></circle>']
    for b in range(0, 360, 10):
        a = -90 + (b - heading)
        if b % 90 == 0:
            p.append(ln(c, c, r - 12, r - 2, a, th['text'], 2))
        else:
            p.append(ln(c, c, r - 7, r - 2, a, th.get('tick_off_major', th['dim']), 1.5))
    for i, b in enumerate([0, 90, 180, 270]):
        a = -90 + (b - heading)
        x, y = P(c, c, r - 24, a)
        col = A_TOK if b == 0 else th['muted']
        p.append(f'<text x="{fm(x)}" y="{fm(y)}" text-anchor="middle" dominant-baseline="central" font-size="14" '
                 f'font-weight="700" fill="{col}" font-family="{th["font_name"]}">{L["cardinals"][i]}</text>')
    a = -90 + (qibla - heading)
    x, y = P(c, c, r - 6, a)
    p.append(f'<rect x="{fm(x - 6)}" y="{fm(y - 6)}" width="12" height="12" rx="2.5" fill="{th["gold"]}" '
             f'stroke="{th["inset"]}" stroke-width="2"></rect>')
    p.append(f'<path d="M{fm(c - 7)} 0 L{fm(c + 7)} 0 L{fm(c)} 9 Z" fill="{A_TOK}"></path>')
    p.append(f'<path d="M{fm(c)} {fm(c - 13)} L{fm(c + 9)} {fm(c + 11)} L{fm(c)} {fm(c + 5)} L{fm(c - 9)} {fm(c + 11)} Z" fill="{th["text"]}"></path>')
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 {size} {size}" role="img" aria-label="{L["compass_aria"]}" '
            f'style="display:block;flex-shrink:0;direction:ltr">{"".join(p)}</svg>')


def gmeter(L, th, size=136, lat=0.18, lon=0.32):
    c = size / 2
    R = c - 6
    p = [f'<circle cx="{fm(c)}" cy="{fm(c)}" r="{fm(R)}" fill="{th["inset"]}" stroke="{th["border"]}" stroke-width="1.5"></circle>',
         f'<circle cx="{fm(c)}" cy="{fm(c)}" r="{fm(R / 2)}" fill="none" stroke="{th["border"]}" stroke-width="1.5"></circle>',
         f'<path d="M{fm(c)} {fm(c - R)}V{fm(c + R)}M{fm(c - R)} {fm(c)}H{fm(c + R)}" stroke="{th["border"]}" stroke-width="1"></path>',
         f'<text x="{fm(c + 4)}" y="{fm(c - R / 2 - 4)}" font-size="10" fill="{th["muted"]}" font-family="{th["num_name"]}">0.5</text>',
         f'<text x="{fm(c + 4)}" y="{fm(c - R + 12)}" font-size="10" fill="{th["muted"]}" font-family="{th["num_name"]}">1.0</text>']
    for k, op in [(0.15, .14), (0.35, .22), (0.55, .32), (0.75, .45)]:
        p.append(f'<circle cx="{fm(c + lat * k * R)}" cy="{fm(c + lon * k * R)}" r="4" fill="{A_TOK}" fill-opacity="{op}"></circle>')
    p.append(f'<circle cx="{fm(c + lat * R)}" cy="{fm(c + lon * R)}" r="7.5" fill="{A_TOK}" stroke="{th["inset"]}" stroke-width="2.5"></circle>')
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 {size} {size}" role="img" aria-label="{L["gm_aria"]}" '
            f'style="display:block;flex-shrink:0;direction:ltr">{"".join(p)}</svg>')


def elevation():
    d = [600 + 18 * math.sin(i / 6.0) + 9 * math.sin(i / 2.3 + 0.8) + i * 0.25 for i in range(48)]
    off = 612 - d[-1]
    return [v + off for v in d]


def sparkline(L, th, w, h, data):
    lo, hi = min(data) - 4, max(data) + 4
    pts = [(2 + i * (w - 10) / (len(data) - 1), h - 4 - (v - lo) / (hi - lo) * (h - 12)) for i, v in enumerate(data)]
    d = 'M' + ' L'.join(f'{fm(x)} {fm(y)}' for x, y in pts)
    area = d + f' L{fm(pts[-1][0])} {h} L{fm(pts[0][0])} {h} Z'
    ex, ey = pts[-1]
    return (f'<svg width="{w}" height="{h}" viewBox="0 0 {w} {h}" role="img" aria-label="{L["elev_aria"]}" style="display:block;direction:ltr">'
            f'<path d="{area}" fill="{A_TOK}" fill-opacity="0.14"></path>'
            f'<path d="{d}" fill="none" stroke="{A_TOK}" stroke-width="2" stroke-linejoin="round" stroke-linecap="round"></path>'
            f'<circle cx="{fm(ex)}" cy="{fm(ey)}" r="4.5" fill="{A_TOK}" stroke="{th["card"]}" stroke-width="2"></circle></svg>')


def map_svg(L, m, route=True, car=(300, 380), vb=(600, 480)):
    W, H = vb
    p = [f'<rect x="0" y="0" width="{W}" height="{H}" fill="{m["bg"]}"></rect>',
         f'<path d="M370 250 L540 236 L556 330 L392 352 Z" fill="{m["park"]}"></path>',
         f'<path d="M-20 455 C120 420 210 500 360 468 S560 420 640 450" fill="none" stroke="{m["water"]}" stroke-width="30"></path>']
    minor = ['M-20 60 L640 78', 'M-20 262 L345 268', 'M-20 330 L360 336', 'M90 -20 L112 500', 'M455 -20 L432 500',
             'M548 -20 L566 500', 'M180 -20 L196 500', 'M-20 400 L250 410', 'M345 268 L640 300']
    for d in minor:
        p.append(f'<path d="{d}" fill="none" stroke="{m["minor"]}" stroke-width="7" stroke-linecap="round"></path>')
    major = ['M300 -20 L300 500', 'M-20 168 L640 184', 'M-20 470 C150 400 380 330 640 240']
    for d in major:
        p.append(f'<path d="{d}" fill="none" stroke="{m["casing"]}" stroke-width="17" stroke-linecap="round"></path>')
    for d in major:
        p.append(f'<path d="{d}" fill="none" stroke="{m["major"]}" stroke-width="11" stroke-linecap="round"></path>')
    cx, cy = car
    if route:
        rd = f'M{cx} {cy} L300 176 L640 184'
        p.append(f'<path d="{rd}" fill="none" stroke="{m["casing"]}" stroke-width="13" stroke-linejoin="round" stroke-linecap="round"></path>')
        p.append(f'<path d="{rd}" fill="none" stroke="{A_TOK}" stroke-width="7" stroke-linejoin="round" stroke-linecap="round"></path>')
    p.append(f'<circle cx="{cx}" cy="{cy}" r="26" fill="{A_TOK}" fill-opacity="0.16"></circle>')
    p.append(f'<circle cx="{cx}" cy="{cy}" r="14" fill="{A_TOK}" stroke="#FFFFFF" stroke-width="3"></circle>')
    p.append(f'<path d="M{cx} {cy - 8} L{cx + 6} {cy + 7} L{cx} {cy + 3} L{cx - 6} {cy + 7} Z" fill="#0B0D10"></path>')
    return (f'<svg width="100%" height="100%" viewBox="0 0 {W} {H}" preserveAspectRatio="xMidYMid slice" role="img" '
            f'aria-label="{L["map_label"]}" style="position:absolute;top:0;left:0;display:block">{"".join(p)}</svg>')


def map_chip(th, txt='Google Maps'):
    return (f'<div style="display:flex;align-items:center;gap:6px;padding:6px 12px;border-radius:999px;background:{th["glass"]};'
            f'font-size:13px;color:{th["text2"]}" dir="ltr">{icon("map", 15, th["text2"])}{txt}</div>')


# ---------------------------------------------------------------- page wrapper
def page(title, L, th, root):
    props = {"accent": {"editor": "color", "default": th['accent'], "options": th['accents']},
             "$preview": {"width": 1280, "height": 720}}
    html = f'''<!doctype html>
<html lang="{L['lang']}" dir="{L['dir']}">
<head>
<meta charset="utf-8">
<title>{title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?{th['fonts']}&amp;display=swap">
<style>
body{{margin:0}}
button{{font-family:inherit;cursor:pointer}}
a{{color:#9AA0A9}}a:hover{{color:#FFFFFF}}
</style>
</helmet>
{root}
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{json.dumps(props, ensure_ascii=False)}'>
class Component extends DCLogic {{
  renderVals() {{
    return {{ accent: this.props.accent ?? '{th['accent']}' }};
  }}
}}
</script>
</body>
</html>
'''
    return html.replace(A_TOK, '{{accent}}')


def root_open(L, th, extra):
    return (f'<div dir="{L["dir"]}" lang="{L["lang"]}" style="width:1280px;height:720px;box-sizing:border-box;overflow:hidden;'
            f'position:relative;background:{th["bg"]};color:{th["text"]};font-family:{th["font"]};{extra}">')


# ================================================================ A — Sport
def board_A(lang):
    L, th = T[lang], TH_A

    def card(inner, h):
        return (f'<div style="height:{h}px;box-sizing:border-box;background:{th["card"]};border:1px solid {th["border"]};'
                f'border-radius:22px;padding:18px 20px;display:flex;flex-direction:column;gap:10px">{inner}</div>')

    head = lambda left, right: f'<div style="display:flex;align-items:center;justify-content:space-between;height:24px">{left}{right}</div>'
    big = lambda v, size=48: f'<span style="font-family:{th["num"]};font-weight:600;font-size:{size}px;line-height:1;color:{th["text"]}">{v}</span>'

    c_heading = card(
        head(label(L['heading'], th),
             f'<span style="display:flex;align-items:center;gap:6px;font-size:13px;color:{th["muted"]}">{kaaba(13, th["gold"], th["inset"])}{L["qibla"]} {N("244°")}</span>') +
        f'<div style="display:flex;align-items:center;gap:18px;flex:1">{compass(L, th, 136)}'
        f'<div style="display:flex;flex-direction:column;gap:6px">{big(N("312°"))}'
        f'<span style="font-size:16px;color:{th["text2"]}">{L["nw"]}</span></div></div>', 238)

    data = elevation()
    c_alt = card(
        head(label(L['alt'], th),
             f'<span style="display:flex;align-items:center;gap:4px;padding:3px 10px;border-radius:999px;background:{th["track"]};'
             f'font-size:13px;color:{th["text2"]}">{icon("up", 13, A_TOK, 2.4)}{L["grade"]} {N("3%")}</span>') +
        f'<div style="display:flex;align-items:baseline;gap:8px">{big("612", 52)}<span style="font-size:18px;color:{th["muted"]}">{L["m"]}</span>'
        f'<span style="font-size:13px;color:{th["muted"]}">{L["asl"]}</span></div>'
        f'<div style="flex:1;display:flex;align-items:flex-end">{sparkline(L, th, 250, 62, data)}</div>'
        f'<div style="display:flex;justify-content:space-between;font-size:12px;color:{th["muted"]}">'
        f'<span>{L["lo"]} {round(min(data))} {L["m"]}</span><span>{L["hi"]} {round(max(data))} {L["m"]}</span></div>', 238)

    c_g = card(
        head(label(L['g'], th), f'<span style="font-size:13px;color:{th["muted"]}">{L["gpeak"]} {N("0.62 G")}</span>') +
        f'<div style="display:flex;align-items:center;gap:18px;flex:1">{gmeter(L, th, 136)}'
        f'<div style="display:flex;flex-direction:column;gap:8px"><div dir="ltr" style="display:flex;align-items:baseline;gap:4px">'
        f'{big("0.37")}<span style="font-family:{th["num"]};font-size:22px;color:{th["muted"]}">G</span></div>'
        f'<span style="font-size:14px;color:{th["text2"]}">{L["long"]} {N("0.32")}</span>'
        f'<span style="font-size:14px;color:{th["text2"]}">{L["lat"]} {N("0.18")}</span></div></div>', 238)

    def cell(lbl, val, unit):
        u = f'<span style="font-size:13px;color:{th["muted"]}">{unit}</span>' if unit else ''
        return (f'<div style="display:flex;flex-direction:column;gap:4px">{label(lbl, th, 13)}'
                f'<div style="display:flex;align-items:baseline;gap:6px">{big(val, 30)}{u}</div></div>')

    c_trip = card(
        head(label(L['trip'], th),
             f'<button type="button" style="display:flex;align-items:center;gap:6px;height:32px;padding:0 12px;border-radius:999px;'
             f'border:1px solid {th["border"]};background:transparent;color:{th["text2"]};font-size:13px">{icon("reset", 14, th["text2"])}{L["reset"]}</button>') +
        f'<div style="display:grid;grid-template-columns:repeat(2, minmax(0, 1fr));gap:14px 12px;flex:1;align-content:center">'
        f'{cell(L["dist"], "42.6", L["km"])}{cell(L["dur"], "0:41", "")}{cell(L["avg"], "62", L["kmh"])}{cell(L["top"], "132", L["kmh"])}</div>', 238)

    media = (f'<div style="width:420px;flex-shrink:0;box-sizing:border-box;background:{th["card"]};border:1px solid {th["border"]};'
             f'border-radius:22px;padding:14px;display:flex;align-items:center;gap:14px">{art(th, 82, 16, "#1F2228")}'
             f'<div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:6px">'
             f'<span style="font-size:17px;font-weight:600;color:{th["text"]}">{L["track"]}</span>'
             f'<span style="font-size:13px;color:{th["muted"]}">{L["artist"]}</span>{progress(th, 38)}</div>'
             f'{media_controls(L, th, 56, 44, 22)}</div>')
    apps = ''.join(app_btn(th, i, t, 110, 20) for i, t in L['apps'])

    root = (root_open(L, th, 'padding:20px 24px;display:flex;flex-direction:column;gap:14px') +
            topbar(L, th) +
            f'<div style="display:flex;gap:14px;height:490px">'
            f'<div style="width:292px;flex-shrink:0;display:flex;flex-direction:column;gap:14px">{c_heading}{c_alt}</div>'
            f'<div style="flex:1;display:flex;align-items:center;justify-content:center">{gauge_sport(L, th)}</div>'
            f'<div style="width:292px;flex-shrink:0;display:flex;flex-direction:column;gap:14px">{c_g}{c_trip}</div></div>'
            f'<div style="display:flex;gap:14px;height:110px">{media}'
            f'<div style="flex:1;display:grid;grid-template-columns:repeat(6, minmax(0, 1fr));gap:10px">{apps}</div></div>'
            '</div>')
    title = 'الخيار أ — رياضي' if lang == 'ar' else 'Option A — Sport'
    return page(title, L, th, root)


# ================================================================ B — Digital cockpit + map
def board_B(lang):
    L, th = T[lang], TH_B
    S = 370
    speed_svg = gauge_seg(L['speed_aria'], th, 0, 220, 0, 87, 2.5, [(v, str(v)) for v in range(0, 221, 20)], S)
    speed = (f'<div style="position:relative;width:{S}px;height:{S}px;flex-shrink:0">{speed_svg}'
             f'<div aria-hidden="true" style="position:absolute;top:104px;left:0;right:0;display:flex;flex-direction:column;align-items:center;gap:0">'
             f'<span style="font-family:{th["num"]};font-weight:300;font-size:108px;line-height:1;color:{th["text"]};letter-spacing:-3px">87</span>'
             f'<span style="font-size:16px;color:{th["muted"]}">{L["kmh"]}</span></div>'
             f'<div style="position:absolute;top:276px;left:0;right:0;display:flex;justify-content:center">'
             f'<div style="display:flex;align-items:center;gap:10px">{limit_sign(40, th["num"])}'
             f'<div style="display:flex;flex-direction:column;gap:1px"><span style="font-size:11px;color:{th["muted"]}">{L["odo"]}</span>'
             f'<span style="font-size:15px;color:{th["text2"]}">12,480 {L["km"]}</span></div></div></div></div>')

    g_svg = gauge_seg(L['g_aria'], th, -1.0, 1.0, 0.0, 0.32, 0.025,
                      [(-1, '1.0'), (-0.5, '0.5'), (0, '0'), (0.5, '0.5'), (1, '1.0')], S, mark_zero=True,
                      end_labels=[(-1, L['brake']), (1, L['accel'])])
    lat_track = (f'<div dir="ltr" style="position:relative;width:132px;height:6px;border-radius:3px;background:{th["seg_off"]}">'
                 f'<div style="position:absolute;left:65px;top:-4px;width:2px;height:14px;background:{th["text2"]}"></div>'
                 f'<div style="position:absolute;left:{66 + round(0.18 * 66) - 6}px;top:-3px;width:12px;height:12px;border-radius:6px;background:{A_TOK}"></div></div>')
    gauge_g = (f'<div style="position:relative;width:{S}px;height:{S}px;flex-shrink:0">{g_svg}'
               f'<div aria-hidden="true" style="position:absolute;top:116px;left:0;right:0;display:flex;flex-direction:column;align-items:center;gap:4px">'
               f'<div dir="ltr" style="display:flex;align-items:baseline;gap:6px"><span style="font-family:{th["num"]};font-weight:300;font-size:92px;line-height:1;color:{th["text"]};letter-spacing:-2px">0.32</span>'
               f'<span style="font-size:24px;color:{th["muted"]}">G</span></div>'
               f'<span style="font-size:14px;color:{th["muted"]}">{L["g"]} · {L["long"]}</span></div>'
               f'<div style="position:absolute;top:282px;left:0;right:0;display:flex;flex-direction:column;align-items:center;gap:8px">'
               f'{lat_track}<span style="font-size:12px;color:{th["muted"]}">{L["lat"]} {N("0.18")}</span></div></div>')

    zbtn = lambda ic, aria: (f'<button type="button" aria-label="{aria}" style="width:44px;height:44px;border:0;background:transparent;'
                             f'display:flex;align-items:center;justify-content:center;padding:0">{icon(ic, 20, th["text"])}</button>')
    map_card = (f'<div style="position:relative;height:392px;border-radius:26px;overflow:hidden;border:1px solid {th["border"]};background:{MAP_DARK["bg"]}">'
                f'{map_svg(L, MAP_DARK, True, (300, 384))}'
                f'<div style="position:absolute;top:14px;inset-inline-start:14px;display:flex;align-items:center;gap:12px;padding:10px 16px 10px 12px;'
                f'border-radius:18px;background:{th["glass"]}">{icon("turn", 30, A_TOK, 2.2)}'
                f'<div style="display:flex;flex-direction:column;gap:1px"><span style="font-size:22px;font-weight:600;color:{th["text"]}">{L["dist_turn"]}</span>'
                f'<span style="font-size:13px;color:{th["muted"]}">{L["turn"]}</span></div></div>'
                f'<div style="position:absolute;top:14px;inset-inline-end:14px">{map_chip(th)}</div>'
                f'<div style="position:absolute;top:120px;inset-inline-end:14px;display:flex;flex-direction:column;border-radius:16px;background:{th["glass"]}">'
                f'{zbtn("plus", L["zin"])}<div style="height:1px;background:{th["border"]};margin:0 10px"></div>{zbtn("minus", L["zout"])}</div>'
                f'<div style="position:absolute;bottom:14px;left:14px;right:14px;display:flex;justify-content:center">'
                f'<div style="display:flex;align-items:center;gap:10px;padding:10px 18px;border-radius:999px;background:{th["glass"]}">'
                f'<span style="font-size:15px;font-weight:600;color:{th["text"]}">{L["eta"]}</span>'
                f'<span style="width:4px;height:4px;border-radius:2px;background:{th["dim"]}"></span>'
                f'<span style="font-size:14px;color:{th["muted"]}">{L["eta2"]}</span></div></div></div>')

    def tile(lbl, body):
        return (f'<div style="flex:1;box-sizing:border-box;height:100px;background:{th["card"]};border:1px solid {th["border"]};border-radius:18px;'
                f'padding:14px 16px;display:flex;flex-direction:column;justify-content:space-between">{label(lbl, th, 13)}{body}</div>')
    num = lambda v, s=30: f'<span style="font-family:{th["num"]};font-weight:400;font-size:{s}px;line-height:1;color:{th["text"]}">{v}</span>'
    t1 = tile(L['heading'], f'<div style="display:flex;align-items:center;gap:10px">{icon("nav", 22, A_TOK, 2, style="transform:rotate(-48deg)")}'
              f'{num(N("312°"))}<span style="font-size:13px;color:{th["muted"]}">{L["nw"]}</span></div>')
    t2 = tile(L['alt'], f'<div style="display:flex;align-items:baseline;gap:8px">{num("612")}<span style="font-size:14px;color:{th["muted"]}">{L["m"]}</span>'
              f'<span style="display:flex;align-items:center;gap:3px;font-size:13px;color:{th["text2"]}">{icon("up", 12, A_TOK, 2.4)}{N("3%")}</span></div>')
    t3 = tile(L['qibla'], f'<div style="display:flex;align-items:center;gap:10px">{kaaba(18, th["gold"], th["inset"])}{num(N("244°"))}'
              f'<span style="font-size:13px;color:{th["muted"]}">{L["qibla_rel"]}</span></div>')

    center = (f'<div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:16px">{map_card}'
              f'<div style="display:flex;gap:12px">{t1}{t2}{t3}</div></div>')

    media = (f'<div style="width:400px;flex-shrink:0;box-sizing:border-box;background:{th["card"]};border:1px solid {th["border"]};'
             f'border-radius:22px;padding:12px 14px;display:flex;align-items:center;gap:12px">{art(th, 66, 14, "#151C24")}'
             f'<div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:5px">'
             f'<span style="font-size:16px;font-weight:500;color:{th["text"]}">{L["track"]}</span>'
             f'<span style="font-size:12px;color:{th["muted"]}">{L["artist"]}</span>{progress(th, 38, 3)}</div>'
             f'{media_controls(L, th, 50, 44, 20)}</div>')
    apps = ''.join(app_btn(th, i, t, 96, 22, 26, 13) for i, t in L['apps'])

    root = (root_open(L, th, 'padding:20px 24px;display:flex;flex-direction:column;gap:12px') +
            topbar(L, th, clock=38, clock_w=400) +
            f'<div style="display:flex;gap:16px;height:508px;align-items:center">{speed}{center}{gauge_g}</div>'
            f'<div style="display:flex;gap:12px;height:96px">{media}'
            f'<div style="flex:1;display:grid;grid-template-columns:repeat(6, minmax(0, 1fr));gap:10px">{apps}</div></div>'
            '</div>')
    title = 'الخيار ب — كوكبت رقمي مع خريطة' if lang == 'ar' else 'Option B — Digital cockpit + map'
    return page(title, L, th, root)


# ================================================================ C — Minimal OLED
def board_C(lang):
    L, th = T[lang], TH_C
    num = lambda v, s, w=300: f'<span style="font-family:{th["num"]};font-weight:{w};font-size:{s}px;line-height:1;color:{th["text"]}">{v}</span>'

    top = f'''<div style="display:flex;align-items:center;justify-content:space-between;height:48px;flex-shrink:0">
<div style="display:flex;align-items:baseline;gap:14px">{num(L['time'], 34)}<span style="font-size:16px;color:{th['muted']}">{L['ampm']}</span>
<span style="font-size:15px;color:{th['muted']}">{L['date_short']}</span></div>
<div style="display:flex;align-items:center;gap:16px">
<div style="display:flex;align-items:center;gap:8px">{icon('gps', 18, th['muted'])}<span style="font-size:14px;color:{th['muted']}">{L['sats']}</span></div>
{icon('bt', 18, th['muted'])}{lang_toggle(L, th)}</div></div>'''

    bar = (f'<div style="position:relative;height:34px">'
           f'<div style="position:absolute;top:0;inset-inline-start:0;inset-inline-end:0;height:6px;border-radius:3px;background:#1A1A1A"></div>'
           f'<div style="position:absolute;top:0;inset-inline-start:0;width:43.5%;height:6px;border-radius:3px;background:{A_TOK}"></div>'
           f'<div style="position:absolute;top:-6px;inset-inline-start:60%;width:2px;height:18px;background:{th["text"]}"></div>'
           f'<span style="position:absolute;top:18px;inset-inline-start:0;font-size:12px;color:{th["muted"]}">0</span>'
           f'<span style="position:absolute;top:18px;inset-inline-start:calc(60% - 12px);font-size:12px;color:{th["muted"]}">120</span>'
           f'<span style="position:absolute;top:18px;inset-inline-end:0;font-size:12px;color:{th["muted"]}">200</span></div>')

    def stat(lbl, val, unit, first=False):
        sep = '' if first else f'border-inline-start:1px solid {th["line"]};padding-inline-start:22px;'
        u = f'<span style="font-size:14px;color:{th["muted"]}">{unit}</span>' if unit else ''
        return (f'<div style="flex:1;{sep}display:flex;flex-direction:column;gap:8px">{label(lbl, th, 13)}'
                f'<div style="display:flex;align-items:baseline;gap:6px">{num(val, 34)}{u}</div></div>')
    stats = (f'<div style="display:flex;gap:22px">{stat(L["heading"], N("312°"), L["nw"], True)}{stat(L["alt"], "612", L["m"])}'
             f'{stat(L["g"], N("0.37"), "G")}{stat(L["trip"], "42.6", L["km"])}</div>')

    speed_col = (f'<div style="flex:1;min-width:0;display:flex;flex-direction:column;justify-content:center;gap:22px">'
                 f'<div style="display:flex;align-items:center;justify-content:space-between">'
                 f'<span style="font-size:15px;color:{th["muted"]};letter-spacing:1px">{L["speed"]}</span>'
                 f'<div style="display:flex;align-items:center;gap:10px"><span style="font-size:13px;color:{th["muted"]}">{L["limit"]}</span>{limit_sign(38, th["num"])}</div></div>'
                 f'<div role="img" aria-label="{L["speed_aria"]}" style="display:flex;align-items:flex-end;gap:16px;height:196px">'
                 f'<span aria-hidden="true" style="font-family:{th["num"]};font-weight:200;font-size:250px;line-height:0.8;letter-spacing:-8px;color:{th["text"]}">87</span>'
                 f'<span aria-hidden="true" style="font-size:24px;color:{th["muted"]};padding-bottom:6px">{L["kmh"]}</span></div>'
                 f'{bar}{stats}'
                 f'<div style="display:flex;align-items:center;gap:28px">'
                 f'<div style="display:flex;align-items:center;gap:8px">{icon("moon", 18, A_TOK)}<span style="font-size:15px;color:{th["text2"]}">{L["prayer"]} · {L["prayer_in"]}</span></div>'
                 f'<div style="display:flex;align-items:center;gap:8px">{kaaba(15, th["gold"], th["inset"])}<span style="font-size:15px;color:{th["text2"]}">{L["qibla"]} {N("244°")}</span></div>'
                 f'</div></div>')

    map_card = (f'<div style="position:relative;height:330px;border-radius:28px;overflow:hidden;border:1px solid {th["border"]};background:{MAP_BLACK["bg"]}">'
                f'{map_svg(L, MAP_BLACK, False, (300, 240))}'
                f'<div style="position:absolute;top:16px;inset-inline-start:16px">{map_chip(th)}</div>'
                f'<div style="position:absolute;bottom:16px;left:16px;right:16px;display:flex;align-items:center;gap:10px">'
                f'<button type="button" style="flex:1;height:52px;border-radius:26px;border:1px solid #2A2A2A;background:{th["glass"]};'
                f'display:flex;align-items:center;gap:10px;padding:0 18px;color:{th["text2"]};font-size:16px">{icon("search", 20, th["text2"])}{L["whereto"]}</button>'
                f'<button type="button" aria-label="{L["voice"]}" style="width:52px;height:52px;border-radius:26px;border:1px solid #2A2A2A;background:{th["glass"]};'
                f'display:flex;align-items:center;justify-content:center;padding:0">{icon("mic", 20, th["text2"])}</button></div></div>')
    media = (f'<div style="height:162px;box-sizing:border-box;border-radius:28px;border:1px solid {th["border"]};background:{th["card"]};'
             f'padding:18px;display:flex;align-items:center;gap:18px">{art(th, 124, 20, "#151515")}'
             f'<div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:8px">'
             f'<span style="font-size:20px;font-weight:500;color:{th["text"]}">{L["track"]}</span>'
             f'<span style="font-size:14px;color:{th["muted"]}">{L["artist"]}</span>{progress(th, 38, 3, "#1F1F1F")}'
             f'{media_controls(L, th, 50, 44, 20)}</div></div>')
    panel = f'<div style="width:470px;flex-shrink:0;display:flex;flex-direction:column;gap:16px">{map_card}{media}</div>'

    def dbtn(ic, t):
        return (f'<button type="button" style="border:0;background:transparent;padding:0;display:flex;flex-direction:column;align-items:center;gap:6px;color:{th["text"]}">'
                f'<span style="width:56px;height:56px;border-radius:28px;border:1px solid #262626;background:#0A0A0A;display:flex;align-items:center;justify-content:center">{icon(ic, 24, th["text"])}</span>'
                f'<span style="font-size:13px;color:{th["muted"]}">{t}</span></button>')
    dock = (f'<div style="height:84px;display:flex;align-items:center;justify-content:center;gap:44px;border-top:1px solid {th["line"]};padding-top:6px;box-sizing:border-box">'
            + ''.join(dbtn(i, t) for i, t in L['apps']) + '</div>')

    root = (root_open(L, th, 'padding:24px 32px;display:flex;flex-direction:column;gap:16px') + top +
            f'<div style="display:flex;gap:32px;height:508px">{speed_col}{panel}</div>' + dock + '</div>')
    title = 'الخيار ج — هادئ OLED' if lang == 'ar' else 'Option C — Minimal OLED'
    return page(title, L, th, root)


# ================================================================ D — Split: Google Maps / CarPlay
def board_D(lang):
    L, th = T[lang], TH_D
    k = 0.56
    gw, gh = round(460 * k), round(430 * k)
    gauge = (f'<div style="position:relative;height:250px;display:flex;justify-content:center">'
             f'<div style="width:{gw}px;height:{gh}px;position:relative"><div style="position:absolute;top:0;left:0;transform:scale({k});transform-origin:0 0">'
             f'{gauge_sport(L, th, bottom=False)}</div></div>'
             f'<div style="position:absolute;top:200px;left:0;right:0;display:flex;justify-content:center">{limit_sign(40, th["num"])}</div></div>')

    big = lambda v, s=28: f'<span style="font-family:{th["num"]};font-weight:600;font-size:{s}px;line-height:1;color:{th["text"]}">{v}</span>'

    def tile(lbl, val, unit, ic=''):
        u = f'<span style="font-size:13px;color:{th["muted"]}">{unit}</span>' if unit else ''
        return (f'<div style="height:72px;box-sizing:border-box;background:{th["card"]};border:1px solid {th["border"]};border-radius:16px;'
                f'padding:10px 14px;display:flex;flex-direction:column;justify-content:space-between">{label(lbl, th, 12)}'
                f'<div style="display:flex;align-items:center;gap:8px">{ic}{big(val)}{u}</div></div>')
    tiles = (f'<div style="display:grid;grid-template-columns:repeat(2, minmax(0, 1fr));gap:10px">'
             f'{tile(L["heading"], N("312°"), L["nw"], icon("nav", 16, A_TOK, 2, style="transform:rotate(-48deg)"))}'
             f'{tile(L["alt"], "612", L["m"])}{tile(L["g"], N("0.37"), "G")}{tile(L["trip"], "42.6", L["km"])}</div>')

    prayer = (f'<div style="height:44px;box-sizing:border-box;display:flex;align-items:center;justify-content:space-between;padding:0 14px;'
              f'border-radius:14px;background:{th["card"]};border:1px solid {th["border"]}">'
              f'<div style="display:flex;align-items:center;gap:8px">{icon("moon", 16, A_TOK)}<span style="font-size:14px;color:{th["text"]}">{L["prayer"]}</span>'
              f'<span style="font-size:13px;color:{th["muted"]}">{L["prayer_in"]}</span></div>'
              f'<div style="display:flex;align-items:center;gap:6px">{kaaba(14, th["gold"], th["inset"])}<span style="font-size:14px;color:{th["text2"]}">{N("244°")}</span></div></div>')

    media = (f'<div style="height:72px;box-sizing:border-box;background:{th["card"]};border:1px solid {th["border"]};border-radius:16px;'
             f'padding:10px 8px 10px 12px;display:flex;align-items:center;gap:10px">{art(th, 50, 12, "#1F2228")}'
             f'<div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:3px"><span style="font-size:15px;font-weight:600">{L["track"]}</span>'
             f'<span style="font-size:12px;color:{th["muted"]}">{L["artist"]}</span></div>{media_controls(L, th, 46, 44, 18)}</div>')

    def ibtn(ic, t, active=False):
        bg = A_TOK if active else th['card']
        col = th['on_acc'] if active else th['text']
        return (f'<button type="button" aria-label="{t}" style="height:56px;border-radius:16px;border:1px solid {th["border"]};background:{bg};'
                f'display:flex;align-items:center;justify-content:center;padding:0">{icon(ic, 24, col)}</button>')
    dock = (f'<div style="display:grid;grid-template-columns:repeat(6, minmax(0, 1fr));gap:9px">'
            + ''.join(ibtn(i, t, i == 'map') for i, t in L['apps']) + '</div>')

    side_top = (f'<div style="height:48px;display:flex;align-items:center;justify-content:space-between">'
                f'<div style="display:flex;align-items:center;gap:12px"><div style="display:flex;align-items:baseline;gap:5px">{big(L["time"], 36)}'
                f'<span style="font-size:14px;color:{th["muted"]}">{L["ampm"]}</span></div>'
                f'<div style="display:flex;flex-direction:column;gap:1px"><span style="font-size:13px">{L["date"]}</span>'
                f'<span style="font-size:11px;color:{th["muted"]}">{L["hijri"]}</span></div></div>{lang_toggle(L, th)}</div>')

    sidebar = (f'<div dir="{L["dir"]}" style="width:372px;flex-shrink:0;display:flex;flex-direction:column;gap:12px">'
               f'{side_top}{gauge}{tiles}{prayer}{media}{dock}</div>')

    def seg(t, active):
        st = f'background:{A_TOK};color:{th["on_acc"]};font-weight:600;' if active else f'background:transparent;color:{th["text2"]};'
        return (f'<button type="button" aria-pressed="{"true" if active else "false"}" style="{st}height:40px;padding:0 16px;border:0;'
                f'border-radius:999px;font-size:14px" dir="ltr">{t}</button>')
    window = (f'<div dir="{L["dir"]}" style="flex:1;min-width:0;position:relative;border-radius:24px;overflow:hidden;border:1px solid {th["border"]};background:{MAP_DARK["bg"]}">'
              f'{map_svg(L, MAP_DARK, True, (300, 392))}'
              f'<div style="position:absolute;top:16px;inset-inline-start:16px;inset-inline-end:16px;display:flex;align-items:center;justify-content:space-between">'
              f'<div role="group" aria-label="{L["source"]}" style="display:flex;gap:2px;padding:4px;border-radius:999px;background:{th["glass"]}">'
              f'{seg("Google Maps", True)}{seg("CarPlay", False)}{seg("Android Auto", False)}</div>'
              f'<button type="button" aria-label="{L["full"]}" style="width:48px;height:48px;border-radius:24px;border:0;background:{th["glass"]};'
              f'display:flex;align-items:center;justify-content:center;padding:0">{icon("expand", 20, th["text"])}</button></div>'
              f'<div style="position:absolute;top:80px;inset-inline-start:16px;width:330px;box-sizing:border-box;padding:16px 18px;border-radius:20px;'
              f'background:{th["glass"]};display:flex;align-items:center;gap:16px">'
              f'<div style="width:60px;height:60px;border-radius:16px;background:{A_TOK};display:flex;align-items:center;justify-content:center;flex-shrink:0">{icon("turn", 34, th["on_acc"], 2.4)}</div>'
              f'<div style="display:flex;flex-direction:column;gap:3px">{big(L["dist_turn"], 34)}'
              f'<span style="font-size:18px;color:{th["text"]}">{L["turn"]}</span><span style="font-size:13px;color:{th["muted"]}">{L["then"]}</span></div></div>'
              f'<div style="position:absolute;bottom:16px;left:16px;right:16px;display:flex;justify-content:center">'
              f'<div style="display:flex;align-items:center;gap:12px;padding:8px 8px 8px 22px;border-radius:999px;background:{th["glass"]}">'
              f'<span style="font-size:17px;font-weight:600">{L["eta"]}</span><span style="width:4px;height:4px;border-radius:2px;background:{th["dim"]}"></span>'
              f'<span style="font-size:15px;color:{th["muted"]}">{L["eta2"]}</span>'
              f'<button type="button" style="height:44px;padding:0 20px;border-radius:22px;border:0;background:#2A2D33;color:{th["text"]};font-size:15px">{L["end"]}</button></div></div>'
              f'</div>')

    root = (f'<div dir="ltr" lang="{L["lang"]}" style="width:1280px;height:720px;box-sizing:border-box;overflow:hidden;position:relative;'
            f'background:{th["bg"]};color:{th["text"]};font-family:{th["font"]};padding:16px;display:flex;gap:16px">'
            f'{sidebar}{window}</div>')
    title = 'الخيار د — تقسيم الشاشة مع Google Maps / CarPlay' if lang == 'ar' else 'Option D — Split screen: Google Maps / CarPlay'
    return page(title, L, th, root)


FILES = [
    ('Main.dc.html', board_A, 'ar'), ('A-en.dc.html', board_A, 'en'),
    ('B-ar.dc.html', board_B, 'ar'), ('B-en.dc.html', board_B, 'en'),
    ('C-ar.dc.html', board_C, 'ar'), ('C-en.dc.html', board_C, 'en'),
    ('D-ar.dc.html', board_D, 'ar'), ('D-en.dc.html', board_D, 'en'),
]
TITLES = {
    'Main.dc.html': 'أ · عربي', 'A-en.dc.html': 'A · English',
    'B-ar.dc.html': 'ب · عربي', 'B-en.dc.html': 'B · English',
    'C-ar.dc.html': 'ج · عربي', 'C-en.dc.html': 'C · English',
    'D-ar.dc.html': 'د · عربي', 'D-en.dc.html': 'D · English',
}
ROW_TITLES = [
    'أ · رياضي  —  A · Sport',
    'ب · كوكبت رقمي مع خريطة  —  B · Digital cockpit + map',
    'ج · هادئ OLED  —  C · Minimal OLED',
    'د · تقسيم الشاشة: Google Maps / CarPlay  —  D · Split: Maps / CarPlay',
]

if __name__ == '__main__':
    for name, fn, lang in FILES:
        with open(os.path.join(OUT, name), 'w', encoding='utf-8') as f:
            f.write(fn(lang))
    boards, notes = {}, {}
    pitch = 720 + 420
    for i, (name, _, lang) in enumerate(FILES):
        row, col = divmod(i, 2)
        boards[name] = {"x": col * 1360, "y": row * pitch, "w": 1280, "h": 720, "title": TITLES[name]}
    for r, t in enumerate(ROW_TITLES):
        notes[f"row{r}"] = {"x": 0, "y": r * pitch - 300, "text": t, "kind": "title1", "maxW": 2640}
    canvas = {"v": 3, "createdOnFiles": {"v": 1, "at": "2026-11-17T17:45:00Z"},
              "title": "لانشر شاشة السيارة — تصاميم مبدئية", "launch": {"view": "canvas"}, "pages": [],
              "boards": boards, "order": [f[0] for f in FILES], "notes": notes, "designSystems": []}
    with open(os.path.join(OUT, 'canvas.json'), 'w', encoding='utf-8') as f:
        json.dump(canvas, f, ensure_ascii=False, indent=1)
    for n in sorted(os.listdir(OUT)):
        print(n, os.path.getsize(os.path.join(OUT, n)))
