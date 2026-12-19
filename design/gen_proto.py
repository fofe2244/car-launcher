"""Generates the interactive launcher prototypes (Design canvas artboards, .dc.html).

Every layout shares one logic class: a GPS-only driving simulation (speed, G, heading,
trip, altitude), time of day with auto brightness, themes, language, and working
sheets for apps / settings / music / phone / maps / CarPlay.

Run:  python gen_proto.py <out-dir>      (writes <out-dir>/<Layout>.dc.html)
"""
import pathlib, sys

OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "proto")
OUT.mkdir(parents=True, exist_ok=True)

# ---------------------------------------------------------------- logic (shared)
LOGIC = r"""
class Component extends DCLogic {
  constructor(props) {
    super(props);
    const d = this.defaults();
    const hist = [];
    for (let i = 0; i < 50; i++) { const x = 41.6 + i * 0.02; hist.push(this.altAt(x)); }
    this.state = { playing: false, scen: 'mix', st: 0, v: 0, gl: 0, gt: 0, hdg: 312,
      dist: 42.6, tsec: 2460, vmax: 132, odo: 12480, alt: this.altAt(42.6), grade: 3, hist: hist,
      tod: 18 * 60 + 12, b: 55, auto: true, lang: 'ar', acc: d.acc, bgk: d.bg, sheet: '', toast: '', toastT: 0,
      limit: 120, margin: 10, run: null, best: 8.4, mi: 0, mplay: true, mpos: 0.32, tab: 'carplay', sats: 12 };
  }
  defaults() { return { acc: '__ACC__', bg: '__BG__' }; }
  componentDidMount() {
    const mq = window.matchMedia ? window.matchMedia('(prefers-reduced-motion: reduce)') : null;
    if (!(mq && mq.matches)) this.setState({ playing: true });
    this.iv = setInterval(() => this.tick(0.1), 100);
  }
  componentWillUnmount() { clearInterval(this.iv); }
  altAt(d) { return 612 + 18 * Math.sin(d * 1.3) + 6 * Math.sin(d * 4.1); }
  plan(s) {
    const city = [[3,0,0,60],[7,50,0,60],[5,50,0,60],[3,25,22,60],[6,60,0,70],[5,0,0,70],[3,0,0,70],[7,45,0,50],[3,20,-24,50],[6,55,0,70],[5,0,0,70]];
    const hwy = [[3,0,0,80],[12,100,0,120],[8,118,0,120],[7,136,0,120],[6,112,3,120],[8,120,0,120],[5,80,-5,80],[6,0,0,80]];
    return s === 'city' ? city : s === 'hwy' ? hwy : city.concat(hwy);
  }
  tick(dt) {
    const s = this.state, n = {};
    if (s.toast && Date.now() - s.toastT > 2600) n.toast = '';
    n.tod = (s.tod + dt / 60) % 1440;
    if (s.mplay) n.mpos = (s.mpos + dt / 210) % 1;
    if (s.playing) {
      const plan = this.plan(s.scen);
      const total = plan.reduce((x, p) => x + p[0], 0);
      const st = (s.st + dt) % total;
      let a = 0, seg = plan[0];
      for (const p of plan) { if (st < a + p[0]) { seg = p; break; } a += p[0]; }
      let v = s.v;
      const tgt = seg[1] + (seg[1] > 0 ? Math.sin(st * 0.9) * 1.5 : 0);
      v = v < tgt ? Math.min(tgt, v + 10.8 * dt) : Math.max(tgt, v - 14.4 * dt);
      const acc = (v - s.v) / 3.6 / dt;
      const turn = v > 5 ? seg[2] : 0;
      n.v = v; n.st = st; n.limit = seg[3];
      if (s.v < 0.5 && v >= 0.5) n.run = 0;
      else if (s.run !== null) { const r = s.run + dt; if (v >= 100) { n.best = r; n.run = null; } else if (v < 0.5) n.run = null; else n.run = r; }
      n.gl = s.gl * 0.8 + (acc / 9.81) * 0.2;
      n.gt = s.gt * 0.8 + ((v / 3.6) * (turn * Math.PI / 180) / 9.81) * 0.2;
      n.hdg = (s.hdg + turn * dt + 360) % 360;
      n.dist = s.dist + v / 3600 * dt;
      n.odo = s.odo + v / 3600 * dt;
      n.tsec = s.tsec + dt;
      n.vmax = Math.max(s.vmax, v);
      n.alt = this.altAt(n.dist);
      const g = (18 * 1.3 * Math.cos(n.dist * 1.3) + 6 * 4.1 * Math.cos(n.dist * 4.1)) / 10;
      n.grade = s.grade * 0.95 + g * 0.05;
      this.k = (this.k || 0) + 1;
      if (this.k % 10 === 0) { n.hist = s.hist.concat([n.alt]).slice(-50); n.sats = 11 + Math.round(Math.abs(Math.sin(st)) * 3); }
    }
    this.setState(n);
  }
  dict(lang) {
    const ar = { dir: 'rtl', heading: 'الاتجاه', qibla: 'القبلة', altitude: 'الارتفاع', aboveSea: 'م فوق سطح البحر', grade: 'ميل',
      gforce: 'قوة التسارع', long: 'طولي', lat: 'جانبي', max: 'الأقصى', trip: 'الرحلة', reset: 'تصفير', distance: 'المسافة',
      duration: 'المدة', avg: 'المتوسط', top: 'الأعلى', odometer: 'عداد المسافات', kmh: 'كم/س', km: 'كم', m: 'م',
      brightness: 'إضاءة الشاشة', bShort: 'الإضاءة', manual: 'يدوي', auto: 'تلقائي', maps: 'الخرائط', carplay: 'CarPlay', phone: 'الهاتف',
      music: 'الموسيقى', apps: 'التطبيقات', settings: 'الإعدادات', inW: 'بعد', minW: 'د', sats: 'قمر', limit: 'الحد',
      turn: 'انعطف يميناً · طريق الملك فهد', arrive: 'الوصول', offline: 'خريطة بدون إنترنت', date: 'الجمعة 18 ديسمبر', hijri: '8 رجب 1448هـ',
      dateShort: 'الجمعة 18 ديسمبر · 8 رجب', left: 'يسارك', right: 'يمينك', ahead: 'أمامك', theme: 'لون الواجهة', bg: 'الخلفية',
      lang: 'اللغة', speedLimit: 'هامش تنبيه السرعة', schedule: 'جدول الإضاءة التلقائية', close: 'إغلاق', back: 'رجوع للرئيسية',
      simApp: 'محاكاة: في الجهاز الحقيقي يفتح التطبيق نفسه هنا', calling: 'جاري الاتصال بـ', opening: 'فتح', recent: 'المكالمات الأخيرة',
      sim: 'المحاكاة', t0100: '0–100 كم/س', last: 'الأخير', live: 'الآن', prayersT: 'أوقات الصلاة', pitch: 'الميل', play: 'تشغيل القيادة', pause: 'إيقاف', city: 'مدينة', hwy: 'طريق سريع', mix: 'مختلط', tod: 'وقت اليوم',
      over: 'تجاوزت الحد!', saher: 'كاميرا ساهر', slowDown: 'خفّف السرعة', roadDb: 'حد الطريق من الخريطة', artist: 'بلوتوث', gmaps: 'خرائط Google', aa: 'Android Auto', ampmA: 'ص', ampmP: 'م',
      dirs: ['شمال', 'شمال شرقي', 'شرق', 'جنوب شرقي', 'جنوب', 'جنوب غربي', 'غرب', 'شمال غربي'],
      ph: { fajr: 'الفجر', day: 'النهار', maghrib: 'المغرب', night: 'الليل' },
      pr: { fajr: 'الفجر', dhuhr: 'الظهر', asr: 'العصر', maghrib: 'المغرب', isha: 'العشاء' } };
    const en = { dir: 'ltr', heading: 'Heading', qibla: 'Qibla', altitude: 'Altitude', aboveSea: 'm above sea level', grade: 'grade',
      gforce: 'G-force', long: 'long', lat: 'lat', max: 'max', trip: 'Trip', reset: 'Reset', distance: 'Distance',
      duration: 'Time', avg: 'Average', top: 'Top', odometer: 'Odometer', kmh: 'km/h', km: 'km', m: 'm',
      brightness: 'Screen brightness', bShort: 'Brightness', manual: 'Manual', auto: 'Auto', maps: 'Maps', carplay: 'CarPlay', phone: 'Phone',
      music: 'Music', apps: 'Apps', settings: 'Settings', inW: 'in', minW: 'min', sats: 'sats', limit: 'Limit',
      turn: 'Turn right · King Fahd Rd', arrive: 'Arrive', offline: 'Offline map', date: 'Fri, Dec 18', hijri: '8 Rajab 1448 AH',
      dateShort: 'Fri, Dec 18 · 8 Rajab', left: 'left', right: 'right', ahead: 'ahead', theme: 'Accent color', bg: 'Background',
      lang: 'Language', speedLimit: 'Speed alert margin', schedule: 'Auto brightness schedule', close: 'Close', back: 'Back to home',
      simApp: 'Simulation: on the head unit the real app opens here', calling: 'Calling', opening: 'Opening', recent: 'Recent calls',
      sim: 'Simulation', t0100: '0–100 km/h', last: 'Last', live: 'Live', prayersT: 'Prayer times', pitch: 'Grade', play: 'Start driving', pause: 'Pause', city: 'City', hwy: 'Highway', mix: 'Mixed', tod: 'Time of day',
      over: 'Over the limit!', saher: 'Speed camera', slowDown: 'Slow down', roadDb: 'Road limit from map', artist: 'Bluetooth', gmaps: 'Google Maps', aa: 'Android Auto', ampmA: 'AM', ampmP: 'PM',
      dirs: ['North', 'Northeast', 'East', 'Southeast', 'South', 'Southwest', 'West', 'Northwest'],
      ph: { fajr: 'Dawn', day: 'Day', maghrib: 'Sunset', night: 'Night' },
      pr: { fajr: 'Fajr', dhuhr: 'Dhuhr', asr: 'Asr', maghrib: 'Maghrib', isha: 'Isha' } };
    return lang === 'en' ? en : ar;
  }
  fmtClock(m, t) {
    const h = Math.floor(m / 60) % 24, mm = Math.floor(m % 60);
    return { time: (((h + 11) % 12) + 1) + ':' + String(mm).padStart(2, '0'), ap: h < 12 ? t.ampmA : t.ampmP };
  }
  autoB(tod) {
    const P = [[312, 40, 'fajr'], [395, 100, 'day'], [1035, 55, 'maghrib'], [1110, 25, 'night']];
    let i = P.length - 1;
    for (let k = 0; k < P.length; k++) if (tod >= P[k][0]) i = k;
    const cur = P[i], prev = P[(i + P.length - 1) % P.length];
    let since = tod - cur[0]; if (since < 0) since += 1440;
    const f = Math.min(1, since / 10);
    return { v: Math.round(prev[1] + (cur[1] - prev[1]) * f), ph: cur[2] };
  }
  renderVals() {
    const s = this.state, t = this.dict(s.lang), self = this;
    const ACC = [['#FF8A3D','برتقالي'],['#4FA8FF','أزرق'],['#2FD9A0','نعناعي'],['#E2C08D','شمباني'],['#FF4D5E','أحمر'],['#9B7CFF','بنفسجي'],['#3FD0E0','سماوي'],['#F5C542','ذهبي']];
    const BGS = { charcoal: ['#08090C','#0F1318','#161B22','#1F252E','#8C96A5','#E9EDF2','فحمي'],
      graphite: ['#15171B','#1D2026','#262A31','#30353D','#9AA3AE','#EEF1F4','رمادي'],
      navy: ['#060B16','#0C1424','#132038','#1C2B46','#8797B2','#E6EEF8','كحلي'],
      black: ['#000000','#0B0B0C','#151517','#222225','#8F8F94','#F4F4F5','أسود'],
      light: ['#E9EDF2','#FFFFFF','#F1F4F8','#D5DBE3','#5A6473','#10141A','نهاري'] };
    const bg = BGS[s.bgk] || BGS.charcoal;
    const v = s.v, vi = Math.round(v);
    const ang = (135 + Math.min(v, 240) / 240 * 270) * Math.PI / 180;
    const ab = this.autoB(s.tod);
    const b = s.auto ? ab.v : s.b;
    const clk = this.fmtClock(s.tod, t);
    const PR = [[312,'fajr'],[715,'dhuhr'],[895,'asr'],[1035,'maghrib'],[1114,'isha']];
    let np = PR.find(p => p[0] > s.tod) || PR[0];
    let rem = np[0] - s.tod; if (rem < 0) rem += 1440; rem = Math.ceil(rem);
    const remTxt = rem >= 60 ? Math.floor(rem / 60) + ':' + String(rem % 60).padStart(2, '0') : rem + ' ' + t.minW;
    const hd = Math.round(s.hdg) % 360;
    let rel = ((244 - hd) + 540) % 360 - 180;
    const relTxt = Math.abs(rel) < 8 ? t.ahead : (rel < 0 ? t.left : t.right) + ' ' + Math.abs(Math.round(rel)) + '°';
    const qa = (244 - hd - 90) * Math.PI / 180;
    const gsc = 38, gx = 56 + Math.max(-1, Math.min(1, s.gt)) * gsc, gy = 56 - Math.max(-1, Math.min(1, s.gl)) * gsc;
    const gTot = Math.sqrt(s.gl * s.gl + s.gt * s.gt);
    const gAbs = Math.min(1, Math.abs(s.gl)) * 120;
    const gDash = s.gl >= 0 ? '0 120 ' + gAbs.toFixed(1) + ' 400' : '0 ' + (120 - gAbs).toFixed(1) + ' ' + gAbs.toFixed(1) + ' 400';
    const h = s.hist, lo = Math.min.apply(null, h), hi = Math.max.apply(null, h), rg = Math.max(8, hi - lo);
    const pts = h.map((a, i) => (i / (h.length - 1) * 290).toFixed(1) + ' ' + (50 - (a - lo) / rg * 42).toFixed(1));
    const spark = 'M' + pts.join('L');
    const dur = Math.floor(s.tsec / 3600) + ':' + String(Math.floor(s.tsec / 60) % 60).padStart(2, '0');
    const over = v > s.limit + s.margin + 0.5;
    const CAM = 1.6, camM = Math.round((CAM - (s.dist % CAM)) * 1000), camOn = camM < 700, camLim = s.limit;
    const tracks = [['اسم المقطع', t.artist], ['أغنية الطريق', 'فرقة الصحراء'], ['ليل الرياض', 'عازف العود']];
    const tr = tracks[s.mi % tracks.length];
    const open = (k) => () => self.setState({ sheet: k });
    const toast = (msg) => self.setState({ toast: msg, toastT: Date.now() });
    const titles = { apps: t.apps, settings: t.settings, music: t.music, phone: t.phone, maps: t.maps, carplay: t.carplay };
    const appNames = s.lang === 'en'
      ? ['YouTube','Spotify','Waze','Anghami','Weather','Files','Camera','Radio','Bluetooth','Calendar','Calculator','Browser']
      : ['يوتيوب','سبوتيفاي','ويز','أنغامي','الطقس','الملفات','الكاميرا','الراديو','بلوتوث','التقويم','الحاسبة','المتصفح'];
    const contacts = s.lang === 'en' ? ['Mom','Abu Fahad','Work','Garage','Home'] : ['الوالدة','أبو فهد','العمل','الورشة','البيت'];
    const sel = 'background:var(--acc);color:#0A0A0A;font-weight:600', idle = 'background:var(--card2);color:var(--mut)';
    const turnLeft = Math.max(0, 400 - Math.round((s.dist * 1000) % 400));
    return {
      t: t, dir: t.dir, gd: t.dir === 'rtl' ? 'to left' : 'to right',
      vars: '--acc:' + s.acc + ';--bg:' + bg[0] + ';--card:' + bg[1] + ';--card2:' + bg[2] + ';--line:' + bg[3] + ';--mut:' + bg[4] + ';--txt:' + bg[5] + ';--gd:' + (t.dir === 'rtl' ? 'to left' : 'to right'),
      speed: vi, spArc: Math.min(v, 240).toFixed(1), spBar: (Math.min(v, 240) / 240 * 100).toFixed(1) + '%',
      nx: (200 + 170 * Math.cos(ang)).toFixed(1), ny: (200 + 170 * Math.sin(ang)).toFixed(1),
      spColor: over ? '#FF5A5F' : 'var(--txt)', over: over, under: !over, limPos: (s.limit / 240 * 100).toFixed(1) + '%', limit: s.limit,
      odo: Math.floor(s.odo).toLocaleString('en-US'),
      hdg: hd, hdgName: t.dirs[Math.round(hd / 45) % 8], rose: 'rotate(' + (-hd) + ' 56 56)',
      qx: (56 + 44 * Math.cos(qa)).toFixed(1), qy: (56 + 44 * Math.sin(qa)).toFixed(1), qrel: relTxt,
      alt: Math.round(s.alt), gradeTxt: (s.grade >= 0 ? '↑ ' : '↓ ') + Math.abs(s.grade).toFixed(0) + '%', gradeColor: s.grade >= 0 ? '#2FD9A0' : '#FFB86B',
      spark: spark, sparkFill: spark + 'L290 54L0 54Z',
      gTot: gTot.toFixed(2), gl: s.gl.toFixed(2), gt: Math.abs(s.gt).toFixed(2), gx: gx.toFixed(1), gy: gy.toFixed(1), gDash: gDash,
      dist: s.dist.toFixed(1), dur: dur, avg: Math.round(s.dist / (s.tsec / 3600)), vmax: Math.round(s.vmax),
      clock: clk.time, ampm: clk.ap, prName: t.pr[np[1]], prTime: this.fmtClock(np[0], t).time, prIn: remTxt, sats: s.sats,
      turnDist: turnLeft + ' ' + t.m,
      b: b, bPct: b + '%', dim: ((100 - b) / 100 * 0.72).toFixed(3),
      autoLabel: s.auto ? t.auto + ' · ' + t.ph[ab.ph] : t.manual,
      autoStyle: s.auto ? sel : idle,
      setB: (e) => self.setState({ b: Number(e.target.value), auto: false }),
      toggleAuto: () => self.setState({ auto: !s.auto }),
      sheetOpen: !!s.sheet, sheetTitle: titles[s.sheet] || '', closeSheet: () => self.setState({ sheet: '' }),
      isApps: s.sheet === 'apps', isSettings: s.sheet === 'settings', isMusic: s.sheet === 'music', isPhone: s.sheet === 'phone',
      isApp: s.sheet === 'maps' || s.sheet === 'carplay', appTitle: titles[s.sheet] || '',
      openApps: open('apps'), openSettings: open('settings'), openMusic: open('music'), openPhone: open('phone'),
      openMaps: open('maps'), openCarplay: open('carplay'),
      apps: appNames.map((n, i) => ({ name: n, letter: n.replace(/^ال/, '').slice(0, 1), tone: ACC[i % 8][0], pick: () => toast(t.opening + ': ' + n + ' (' + t.sim + ')') })),
      contacts: contacts.map((n, i) => ({ name: n, letter: n.slice(0, 1), when: (s.lang === 'en' ? ['10:42', '09:15', 'Yesterday', 'Yesterday', 'Wed'] : ['10:42', '09:15', 'أمس', 'أمس', 'الأربعاء'])[i], call: () => toast(t.calling + ' ' + n + '… (' + t.sim + ')') })),
      themes: ACC.map(a => ({ c: a[0], name: a[1], ring: a[0] === s.acc ? 'box-shadow:0 0 0 3px var(--bg),0 0 0 5px ' + a[0] : '', pick: () => self.setState({ acc: a[0] }) })),
      bgs: Object.keys(BGS).map(k => ({ c: BGS[k][1], name: BGS[k][6], ring: k === s.bgk ? 'box-shadow:0 0 0 2px var(--acc)' : 'box-shadow:0 0 0 1px #3A3F47', pick: () => self.setState({ bgk: k }) })),
      phases: [['fajr', 40, '5:12'], ['day', 100, '6:35'], ['maghrib', 55, '5:15'], ['night', 25, '6:30']].map(p => ({ name: t.ph[p[0]], pct: p[1] + '%', when: p[2], cur: ab.ph === p[0] ? 'border-color:var(--acc)' : '' })),
      arStyle: s.lang === 'ar' ? sel : 'color:var(--mut)', enStyle: s.lang === 'en' ? sel : 'color:var(--mut)',
      setAr: () => self.setState({ lang: 'ar' }), setEn: () => self.setState({ lang: 'en' }),
      limitUp: () => self.setState({ margin: Math.min(20, s.margin + 5) }), limitDown: () => self.setState({ margin: Math.max(0, s.margin - 5) }), marginTxt: '+' + s.margin,
      camOn: camOn, camM: camM + ' ' + t.m, camLim: camLim, camFast: camOn && v > camLim + 0.5, camPct: ((700 - camM) / 7).toFixed(0) + '%',
      resetTrip: () => self.setState({ dist: 0, tsec: 0.001, vmax: 0 }),
      track: tr[0], artist: tr[1], mPct: (s.mpos * 100).toFixed(1) + '%', mplay: s.mplay, mpause: !s.mplay,
      togglePlay: () => self.setState({ mplay: !s.mplay }),
      nextTrack: () => self.setState({ mi: s.mi + 1, mpos: 0 }), prevTrack: () => self.setState({ mi: (s.mi + 2) % 3, mpos: 0 }),
      toastOn: !!s.toast, toastMsg: s.toast,
      tabCar: s.tab === 'carplay' ? sel : '', tabG: s.tab === 'gmaps' ? sel : '', tabAA: s.tab === 'aa' ? sel : '',
      setTabCar: () => self.setState({ tab: 'carplay' }), setTabG: () => self.setState({ tab: 'gmaps' }), setTabAA: () => self.setState({ tab: 'aa' }),
      tabName: s.tab === 'gmaps' ? t.gmaps : s.tab === 'aa' ? t.aa : 'CarPlay',
      playing: s.playing, paused: !s.playing, playLabel: s.playing ? t.pause : t.play,
      togglePlayDrive: () => self.setState({ playing: !s.playing }),
      scens: [['city', t.city], ['hwy', t.hwy], ['mix', t.mix]].map(x => ({ name: x[1], st: s.scen === x[0] ? sel : idle, pick: () => self.setState({ scen: x[0], st: 0 }) })),
      spDeg: (135 + Math.min(v, 240) / 240 * 270).toFixed(1), roseDeg: 'rotate(' + (-hd) + ' 200 200)',
      tapeV: 'translate(0 ' + (v * 6).toFixed(1) + ')', tapeA: 'translate(0 ' + ((s.alt - 500) * 3).toFixed(1) + ')', tapeH: 'translate(' + (-s.hdg * 4).toFixed(1) + ' 0)',
      horizon: 'translate(0 ' + (s.grade * 6).toFixed(1) + ') rotate(' + (-s.gt * 25).toFixed(1) + ' 300 180)',
      segs: Array.from({ length: 48 }, (_, i) => ({ st: 'height:' + (26 + i * 1.6).toFixed(0) + 'px;background:' + (v >= i * 5 + 2.5 ? (i * 5 >= s.limit ? '#FF4D5E' : i * 5 >= s.limit - 20 ? '#F5C542' : 'var(--acc)') : 'var(--card2)') })),
      runTxt: s.run !== null ? s.run.toFixed(1) : '—', bestTxt: s.best.toFixed(1), running: s.run !== null,
      prayers: PR.map(p => ({ name: t.pr[p[1]], time: this.fmtClock(p[0], t).time, st: p === np ? 'background:var(--acc);color:#0A0A0A;font-weight:600' : 'color:var(--txt)' })),
      todVal: Math.floor(s.tod), todPct: (s.tod / 1439 * 100).toFixed(1) + '%', todLabel: clk.time + ' ' + clk.ap,
      setTod: (e) => self.setState({ tod: Number(e.target.value) })
    };
  }
}
"""

# ---------------------------------------------------------------- shared css / chrome
def head(title, fonts):
    return f"""<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<title>{title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link href="https://fonts.googleapis.com/css2?{fonts}&amp;display=swap" rel="stylesheet">
<style>
body{{margin:0;background:#050608}}
a{{color:#FF8A3D}}a:hover{{color:#FFB07A}}
.rng{{-webkit-appearance:none;appearance:none;width:100%;height:28px;background:transparent;margin:0;cursor:pointer}}
.rng::-webkit-slider-runnable-track{{height:8px;border-radius:99px;background:linear-gradient(var(--gd),var(--acc) var(--p),var(--line) var(--p))}}
.rng::-webkit-slider-thumb{{-webkit-appearance:none;width:24px;height:24px;border-radius:50%;background:#fff;margin-top:-8px;box-shadow:0 0 0 5px color-mix(in srgb,var(--acc) 30%,transparent)}}
.rng::-moz-range-track{{height:8px;border-radius:99px;background:var(--line)}}
.rng::-moz-range-progress{{height:8px;border-radius:99px;background:var(--acc)}}
.rng::-moz-range-thumb{{width:22px;height:22px;border:0;border-radius:50%;background:#fff}}
.app{{all:unset;cursor:pointer;flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:8px;border-radius:18px;background:var(--card);border:1px solid var(--line);color:var(--txt);font-size:14px;transition:transform .12s}}
.app:hover{{background:var(--card2)}}.app:active{{transform:scale(.96)}}
.btn{{all:unset;cursor:pointer;box-sizing:border-box;display:inline-flex;align-items:center;justify-content:center;gap:8px}}
.btn:active{{transform:scale(.96)}}
.btn:focus-visible,.app:focus-visible{{outline:2px solid var(--acc);outline-offset:2px}}
@keyframes pulse{{from{{opacity:1}}to{{opacity:.35}}}}
.pulse{{animation:pulse .5s ease-in-out infinite alternate}}
@media (prefers-reduced-motion: reduce){{.pulse{{animation:none}}}}
</style>
</helmet>
"""

SUN = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="var(--acc)" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/></svg>'
CLOSE = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>'
IC = {
 'maps': '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" aria-hidden="true"><path d="M3 6l6-3 6 3 6-3v15l-6 3-6-3-6 3z"/><path d="M9 3v15M15 6v15"/></svg>',
 'carplay': '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true"><rect x="7" y="2" width="10" height="20" rx="2.5"/><path d="M11 18h2"/></svg>',
 'phone': '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" aria-hidden="true"><path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z"/></svg>',
 'music': '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true"><path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/></svg>',
 'apps': '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true"><rect x="3" y="3" width="7" height="7" rx="2"/><rect x="14" y="3" width="7" height="7" rx="2"/><rect x="3" y="14" width="7" height="7" rx="2"/><rect x="14" y="14" width="7" height="7" rx="2"/></svg>',
 'settings': '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true"><path d="M4 7h10M18 7h2M4 17h4M12 17h8"/><circle cx="16" cy="7" r="2"/><circle cx="10" cy="17" r="2"/></svg>',
}
PLAY = '<svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M7 4l13 8-13 8z"/></svg>'
PAUSE = '<svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><rect x="6" y="4" width="4" height="16" rx="1"/><rect x="14" y="4" width="4" height="16" rx="1"/></svg>'
NEXT = '<svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M5 5l10 7-10 7zM17 5h2v14h-2z"/></svg>'
PREV = '<svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M19 5L9 12l10 7zM5 5h2v14H5z"/></svg>'

def dock_buttons():
    return '\n'.join(f'<button class="app" onClick="{{{{open{k.capitalize() if k!="carplay" else "Carplay"}}}}}">{IC[k]}{{{{t.{k}}}}}</button>'
                     for k in ['maps', 'carplay', 'phone', 'music', 'apps', 'settings'])

def bright_widget(fid, num_font):
    return f"""<div style="display:flex;align-items:center;justify-content:space-between;gap:10px">
<div style="display:flex;align-items:center;gap:8px">{SUN}<label for="{fid}" style="font-size:15px">{{{{t.brightness}}}}</label><span style="font-family:{num_font};font-size:20px;font-weight:500">{{{{bPct}}}}</span></div>
<button class="btn" onClick="{{{{toggleAuto}}}}" style="height:32px;padding:0 12px;border-radius:99px;font-size:13px;{{{{autoStyle}}}}">{{{{autoLabel}}}}</button>
</div>
<input id="{fid}" class="rng" type="range" min="5" max="100" value="{{{{b}}}}" onChange="{{{{setB}}}}" style="--p:{{{{bPct}}}}">"""

TOPBAR = """<div style="height:56px;display:flex;align-items:center;justify-content:space-between">
<div style="display:flex;align-items:center;gap:16px">
<div style="display:flex;align-items:baseline;gap:6px"><span style="font-family:__NUM__;font-weight:500;font-size:44px;line-height:1">{{clock}}</span><span style="font-size:15px;color:var(--mut)">{{ampm}}</span></div>
<div style="width:1px;height:34px;background:var(--line)"></div>
<div style="display:flex;flex-direction:column;gap:2px"><span style="font-size:15px">{{t.date}}</span><span style="font-size:13px;color:var(--mut)">{{t.hijri}}</span></div>
</div>
<div style="display:flex;align-items:center;gap:10px;height:44px;padding:0 18px;border-radius:99px;background:var(--card);border:1px solid var(--line)">
<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="var(--acc)" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z"/></svg>
<span style="font-size:15px">{{prName}} {{prTime}}</span><span style="width:4px;height:4px;border-radius:50%;background:var(--mut)"></span><span style="font-size:14px;color:var(--mut)">{{t.inW}} {{prIn}}</span>
</div>
<div style="display:flex;align-items:center;gap:14px">
<div style="display:flex;align-items:center;gap:8px;color:var(--mut);font-size:14px"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2FD9A0" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3"/></svg>{{sats}} {{t.sats}}</div>
<div style="display:flex;padding:4px;border-radius:99px;background:var(--card);border:1px solid var(--line)">
<button class="btn" onClick="{{setAr}}" style="height:36px;min-width:44px;border-radius:99px;font-size:15px;{{arStyle}}" aria-label="العربية">ع</button>
<button class="btn" onClick="{{setEn}}" style="height:36px;min-width:44px;border-radius:99px;font-size:14px;{{enStyle}}" aria-label="English">EN</button>
</div>
</div>
</div>"""

# overlays inside the 1280x720 screen: sheets, toast, brightness dim
def overlays(num_font):
    return f"""
<sc-if value="{{{{sheetOpen}}}}" hint-placeholder-val="{{{{ false }}}}">
<div style="position:absolute;inset:0;z-index:20;background:rgba(0,0,0,.6);display:flex;align-items:center;justify-content:center">
<div style="width:1000px;height:580px;box-sizing:border-box;border-radius:28px;background:var(--card);border:1px solid var(--line);padding:22px 26px;display:flex;flex-direction:column;gap:16px">
<div style="display:flex;align-items:center;justify-content:space-between"><h2 style="margin:0;font-size:24px;font-weight:500">{{{{sheetTitle}}}}</h2>
<button class="btn" onClick="{{{{closeSheet}}}}" aria-label="{{{{t.close}}}}" style="width:48px;height:48px;border-radius:14px;background:var(--card2);color:var(--txt)">{CLOSE}</button></div>

<sc-if value="{{{{isApps}}}}" hint-placeholder-val="{{{{ false }}}}">
<div style="display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:14px">
<sc-for list="{{{{apps}}}}" as="a" hint-placeholder-count="12">
<button class="btn" onClick="{{{{a.pick}}}}" style="flex-direction:column;height:128px;border-radius:20px;background:var(--card2);border:1px solid var(--line);color:var(--txt);font-size:14px">
<span style="width:58px;height:58px;border-radius:16px;display:flex;align-items:center;justify-content:center;font-size:24px;font-weight:600;color:#0A0A0A;background:{{{{a.tone}}}}">{{{{a.letter}}}}</span>{{{{a.name}}}}</button>
</sc-for>
</div>
</sc-if>

<sc-if value="{{{{isSettings}}}}" hint-placeholder-val="{{{{ false }}}}">
<div style="flex:1;display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px;min-height:0">
<div style="display:flex;flex-direction:column;gap:14px">
<div style="border-radius:18px;background:var(--card2);padding:16px 18px;display:flex;flex-direction:column;gap:12px"><span style="font-size:14px;color:var(--mut)">{{{{t.theme}}}}</span>
<div style="display:flex;gap:10px;flex-wrap:wrap"><sc-for list="{{{{themes}}}}" as="th" hint-placeholder-count="8"><button class="btn" onClick="{{{{th.pick}}}}" aria-label="{{{{th.name}}}}" style="width:38px;height:38px;border-radius:50%;background:{{{{th.c}}}};{{{{th.ring}}}}"></button></sc-for></div></div>
<div style="border-radius:18px;background:var(--card2);padding:16px 18px;display:flex;flex-direction:column;gap:12px"><span style="font-size:14px;color:var(--mut)">{{{{t.bg}}}}</span>
<div style="display:flex;gap:10px"><sc-for list="{{{{bgs}}}}" as="g" hint-placeholder-count="4"><button class="btn" onClick="{{{{g.pick}}}}" style="flex:1;height:48px;border-radius:12px;background:{{{{g.c}}}};color:var(--txt);font-size:14px;{{{{g.ring}}}}">{{{{g.name}}}}</button></sc-for></div></div>
<div style="display:flex;gap:14px">
<div style="flex:1;border-radius:18px;background:var(--card2);padding:14px 18px;display:flex;align-items:center;justify-content:space-between"><span style="font-size:14px;color:var(--mut)">{{{{t.lang}}}}</span>
<div style="display:flex;gap:4px"><button class="btn" onClick="{{{{setAr}}}}" style="height:40px;min-width:52px;border-radius:10px;{{{{arStyle}}}}">عربي</button><button class="btn" onClick="{{{{setEn}}}}" style="height:40px;min-width:52px;border-radius:10px;{{{{enStyle}}}}">EN</button></div></div>
<div style="flex:1;border-radius:18px;background:var(--card2);padding:14px 18px;display:flex;align-items:center;justify-content:space-between"><span style="font-size:14px;color:var(--mut)">{{{{t.speedLimit}}}}</span>
<div style="display:flex;align-items:center;gap:8px"><button class="btn" onClick="{{{{limitDown}}}}" aria-label="-5" style="width:40px;height:40px;border-radius:10px;background:var(--line);color:var(--txt);font-size:20px">−</button><span style="font-family:{num_font};font-size:22px;min-width:40px;text-align:center">{{{{marginTxt}}}}</span><button class="btn" onClick="{{{{limitUp}}}}" aria-label="+10" style="width:40px;height:40px;border-radius:10px;background:var(--line);color:var(--txt);font-size:20px">+</button></div></div>
</div>
</div>
<div style="border-radius:18px;background:var(--card2);padding:16px 18px;display:flex;flex-direction:column;gap:12px">
{bright_widget('brS', num_font)}
<span style="font-size:14px;color:var(--mut);margin-top:6px">{{{{t.schedule}}}}</span>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px">
<sc-for list="{{{{phases}}}}" as="p" hint-placeholder-count="4">
<div style="border-radius:14px;border:1px solid var(--line);padding:12px 14px;display:flex;flex-direction:column;gap:6px;{{{{p.cur}}}}"><div style="display:flex;justify-content:space-between;font-size:14px"><span>{{{{p.name}}}}</span><span style="color:var(--mut)">{{{{p.when}}}}</span></div>
<span style="font-family:{num_font};font-size:28px;font-weight:500;line-height:1">{{{{p.pct}}}}</span>
<div style="height:5px;border-radius:99px;background:var(--line);overflow:hidden"><div style="height:100%;background:var(--acc);width:{{{{p.pct}}}}"></div></div></div>
</sc-for>
</div>
</div>
</div>
</sc-if>

<sc-if value="{{{{isMusic}}}}" hint-placeholder-val="{{{{ false }}}}">
<div style="flex:1;display:flex;align-items:center;gap:36px;padding:0 20px">
<div style="width:300px;height:300px;border-radius:28px;background:var(--card2);border:1px solid var(--line);display:flex;align-items:center;justify-content:center;color:var(--acc)"><svg width="120" height="120" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.2" aria-hidden="true"><path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/></svg></div>
<div style="flex:1;display:flex;flex-direction:column;gap:18px">
<div style="display:flex;flex-direction:column;gap:4px"><span style="font-size:30px;font-weight:500">{{{{track}}}}</span><span style="font-size:17px;color:var(--mut)">{{{{artist}}}}</span></div>
<div style="height:6px;border-radius:99px;background:var(--line);overflow:hidden"><div style="height:100%;background:var(--acc);width:{{{{mPct}}}}"></div></div>
<div style="display:flex;align-items:center;gap:22px">
<button class="btn" onClick="{{{{prevTrack}}}}" aria-label="السابق" style="width:64px;height:64px;border-radius:50%;background:var(--card2);color:var(--txt)">{PREV}</button>
<button class="btn" onClick="{{{{togglePlay}}}}" aria-label="تشغيل أو إيقاف" style="width:84px;height:84px;border-radius:50%;background:var(--acc);color:#0A0A0A"><sc-if value="{{{{mplay}}}}" hint-placeholder-val="{{{{ true }}}}">{PAUSE}</sc-if><sc-if value="{{{{mpause}}}}" hint-placeholder-val="{{{{ false }}}}">{PLAY}</sc-if></button>
<button class="btn" onClick="{{{{nextTrack}}}}" aria-label="التالي" style="width:64px;height:64px;border-radius:50%;background:var(--card2);color:var(--txt)">{NEXT}</button>
</div>
</div>
</div>
</sc-if>

<sc-if value="{{{{isPhone}}}}" hint-placeholder-val="{{{{ false }}}}">
<span style="font-size:14px;color:var(--mut)">{{{{t.recent}}}}</span>
<div style="display:flex;flex-direction:column;gap:10px">
<sc-for list="{{{{contacts}}}}" as="c" hint-placeholder-count="5">
<div style="display:flex;align-items:center;gap:14px;height:70px;padding:0 16px;border-radius:16px;background:var(--card2)">
<span style="width:44px;height:44px;border-radius:50%;background:var(--line);display:flex;align-items:center;justify-content:center;font-size:18px">{{{{c.letter}}}}</span>
<span style="flex:1;font-size:18px">{{{{c.name}}}}</span><span style="font-size:14px;color:var(--mut)">{{{{c.when}}}}</span>
<button class="btn" onClick="{{{{c.call}}}}" aria-label="اتصال" style="width:52px;height:52px;border-radius:50%;background:#2FD9A0;color:#062016">{IC['phone']}</button>
</div>
</sc-for>
</div>
</sc-if>

<sc-if value="{{{{isApp}}}}" hint-placeholder-val="{{{{ false }}}}">
<div style="flex:1;border-radius:20px;overflow:hidden;position:relative;background:var(--bg);border:1px solid var(--line)">
<svg width="100%" height="100%" viewBox="0 0 950 430" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><g stroke="var(--card2)" stroke-width="14" fill="none" stroke-linecap="round"><path d="M-20 120L980 80M-20 330L980 300M240 -20L280 460M700 -20L660 460"/></g><path d="M470 460L462 300L456 190L640 180L660 -10" fill="none" stroke="var(--acc)" stroke-width="8" stroke-linecap="round" stroke-linejoin="round"/><path d="M462 290l14 32-14-8-14 8z" fill="var(--txt)"/></svg>
<div style="position:absolute;top:14px;right:14px;left:14px;padding:12px 16px;border-radius:14px;background:var(--card);font-size:15px;color:var(--mut)">{{{{appTitle}}}} · {{{{t.simApp}}}}</div>
<button class="btn" onClick="{{{{closeSheet}}}}" style="position:absolute;bottom:14px;left:50%;transform:translateX(-50%);height:52px;padding:0 26px;border-radius:99px;background:var(--acc);color:#0A0A0A;font-size:16px;font-weight:600">{{{{t.back}}}}</button>
</div>
</sc-if>
</div>
</div>
</sc-if>


<sc-if value="{{{{camOn}}}}" hint-placeholder-val="{{{{ false }}}}">
<div dir="{{{{dir}}}}" style="position:absolute;top:74px;left:50%;transform:translateX(-50%);z-index:15;min-width:380px;box-sizing:border-box;padding:10px 14px 10px 10px;border-radius:20px;background:#15171B;border:2px solid #F5C542;box-shadow:0 10px 30px rgba(0,0,0,.45);display:flex;align-items:center;gap:14px;color:#F4F5F7;overflow:hidden">
<span style="width:56px;height:56px;border-radius:50%;background:#fff;border:6px solid #E5484D;box-sizing:border-box;display:flex;align-items:center;justify-content:center;color:#111;font-family:{num_font};font-weight:700;font-size:22px;flex-shrink:0">{{{{camLim}}}}</span>
<span style="width:44px;height:44px;border-radius:12px;background:#F5C542;display:flex;align-items:center;justify-content:center;flex-shrink:0"><svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#111" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="7" width="14" height="10" rx="2"/><path d="M17 10l4-2v8l-4-2"/><circle cx="10" cy="12" r="2.5"/></svg></span>
<span style="display:flex;flex-direction:column;gap:2px;flex:1"><b style="font-size:17px;font-weight:600">{{{{t.saher}}}} · {{{{camM}}}}</b>
<sc-if value="{{{{camFast}}}}" hint-placeholder-val="{{{{ false }}}}"><span class="pulse" style="font-size:14px;color:#FF6B6F;font-weight:600">{{{{t.slowDown}}}}</span></sc-if>
<span style="font-size:12px;color:#9AA1AC">{{{{t.roadDb}}}}</span></span>
<div style="position:absolute;left:0;bottom:0;height:3px;background:#F5C542;width:{{{{camPct}}}}"></div>
</div>
</sc-if>
<sc-if value="{{{{toastOn}}}}" hint-placeholder-val="{{{{ false }}}}">
<div style="position:absolute;bottom:130px;left:50%;transform:translateX(-50%);z-index:30;padding:14px 22px;border-radius:99px;background:var(--txt);color:var(--bg);font-size:15px;white-space:nowrap">{{{{toastMsg}}}}</div>
</sc-if>
<div style="position:absolute;inset:0;z-index:40;background:#000;opacity:{{{{dim}}}};pointer-events:none"></div>"""

SIMBAR = """<div style="height:80px;box-sizing:border-box;padding:0 20px;display:flex;align-items:center;gap:18px;background:#101216;border-top:1px solid #23262C;color:#C9CED6;font-family:'Readex Pro',sans-serif">
<span style="font-size:12px;color:#7A818C;letter-spacing:.5px">{{t.sim}}</span>
<button class="btn" onClick="{{togglePlayDrive}}" style="height:44px;padding:0 18px;border-radius:12px;background:var(--acc);color:#0A0A0A;font-size:14px;font-weight:600"><sc-if value="{{playing}}" hint-placeholder-val="{{ true }}">""" + PAUSE + """</sc-if><sc-if value="{{paused}}" hint-placeholder-val="{{ false }}">""" + PLAY + """</sc-if>{{playLabel}}</button>
<div style="display:flex;gap:4px;padding:4px;border-radius:12px;background:#1A1D22"><sc-for list="{{scens}}" as="sc" hint-placeholder-count="3"><button class="btn" onClick="{{sc.pick}}" style="height:36px;padding:0 12px;border-radius:9px;font-size:13px;{{sc.st}}">{{sc.name}}</button></sc-for></div>
<label for="todR" style="font-size:13px;color:#7A818C;white-space:nowrap">{{t.tod}} <b style="color:#E6E9EE;font-weight:500">{{todLabel}}</b></label>
<input id="todR" class="rng" type="range" min="0" max="1439" value="{{todVal}}" onChange="{{setTod}}" style="--p:{{todPct}};width:200px;flex-shrink:0">
<div style="display:flex;gap:8px;margin-inline-start:auto"><sc-for list="{{themes}}" as="th" hint-placeholder-count="8"><button class="btn" onClick="{{th.pick}}" aria-label="{{th.name}}" style="width:26px;height:26px;border-radius:50%;background:{{th.c}};{{th.ring}}"></button></sc-for></div>
<div style="display:flex;gap:6px"><sc-for list="{{bgs}}" as="g" hint-placeholder-count="4"><button class="btn" onClick="{{g.pick}}" aria-label="{{g.name}}" style="width:26px;height:26px;border-radius:8px;background:{{g.c}};{{g.ring}}"></button></sc-for></div>
</div>"""

def frame(screen, num_font):
    return f"""<div dir="{{{{dir}}}}" style="width:1280px;height:800px;display:flex;flex-direction:column;background:#050608;{{{{vars}}}}">
<div style="position:relative;width:1280px;height:720px;overflow:hidden;background:var(--bg);color:var(--txt);font-family:inherit">
{screen}
{overlays(num_font)}
</div>
{SIMBAR}
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{{"$preview":{{"width":1280,"height":800}}}}'>
__LOGIC__
</script>
</body>
</html>
"""

def card(style=''):
    return f'border-radius:22px;background:var(--card);border:1px solid var(--line);{style}'

# ---------------------------------------------------------------- layout 1 · Orbit
N1 = "'Saira Condensed',sans-serif"
ORBIT = """<div style="position:absolute;inset:0;box-sizing:border-box;padding:20px 24px;display:flex;flex-direction:column;gap:16px;font-family:'Readex Pro',sans-serif">
""" + TOPBAR.replace('__NUM__', N1) + """
<div style="flex:1;display:grid;grid-template-columns:330px minmax(0,1fr) 330px;gap:16px;min-height:0">
<div style="display:flex;flex-direction:column;gap:16px">
<div style="flex:1;""" + card('padding:18px 20px;display:flex;flex-direction:column;justify-content:space-between') + """">
<div style="display:flex;justify-content:space-between;font-size:14px;color:var(--mut)"><span>{{t.heading}}</span><span>{{t.qibla}} <b style="color:#E8C872;font-weight:500">244°</b> · {{qrel}}</span></div>
<div style="display:flex;align-items:center;justify-content:space-between">
<div style="display:flex;flex-direction:column"><span style="font-family:""" + N1 + """;font-size:60px;font-weight:500;line-height:1">{{hdg}}°</span><span style="font-size:15px;color:var(--mut)">{{hdgName}}</span></div>
<svg width="112" height="112" viewBox="0 0 112 112" role="img" aria-label="compass"><g transform="{{rose}}"><circle cx="56" cy="56" r="50" fill="none" stroke="var(--line)" stroke-width="2"/><circle cx="56" cy="56" r="50" fill="none" stroke="var(--mut)" stroke-width="6" stroke-dasharray="1 12.1" opacity=".5"/><text x="56" y="18" text-anchor="middle" font-size="12" fill="var(--acc)" font-family="Readex Pro">N</text></g><circle cx="{{qx}}" cy="{{qy}}" r="6" fill="#E8C872"/><path d="M56 32l9 30-9-6-9 6z" fill="var(--acc)"/></svg>
</div>
</div>
<div style="flex:1;""" + card('padding:18px 20px;display:flex;flex-direction:column;justify-content:space-between') + """">
<div style="display:flex;justify-content:space-between;font-size:14px;color:var(--mut)"><span>{{t.altitude}}</span><span style="color:{{gradeColor}}">{{gradeTxt}} {{t.grade}}</span></div>
<div style="display:flex;align-items:baseline;gap:8px"><span style="font-family:""" + N1 + """;font-size:56px;font-weight:500;line-height:1">{{alt}}</span><span style="font-size:14px;color:var(--mut)">{{t.aboveSea}}</span></div>
<svg width="290" height="54" viewBox="0 0 290 54" aria-hidden="true"><path d="{{sparkFill}}" fill="var(--acc)" opacity=".12"/><path d="{{spark}}" fill="none" stroke="var(--acc)" stroke-width="2"/></svg>
</div>
</div>
<div dir="ltr" style="position:relative;display:flex;align-items:center;justify-content:center">
<svg width="470" height="470" viewBox="0 0 400 400" role="img" aria-label="speedometer">
<path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" fill="none" stroke="var(--card2)" stroke-width="14" stroke-linecap="round"/>
<path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" pathLength="240" fill="none" stroke="var(--acc)" stroke-width="14" stroke-linecap="round" stroke-dasharray="{{spArc}} 400"/>
<path d="M93.9 306.1A150 150 0 1 1 306.1 306.1" pathLength="240" fill="none" stroke="var(--line)" stroke-width="8" stroke-dasharray="0.5 4.5"/>
<path d="M93.9 306.1A150 150 0 1 1 306.1 306.1" pathLength="240" fill="none" stroke="var(--mut)" stroke-width="12" stroke-dasharray="0.7 19.3" stroke-dashoffset="0.35"/>
<rect x="197" y="20" width="6" height="22" rx="3" fill="#FF4D4D"/>
<circle cx="{{nx}}" cy="{{ny}}" r="9" fill="#fff"/>
<g font-family="Saira Condensed" font-size="19" fill="var(--mut)" text-anchor="middle" dominant-baseline="central"><text x="111.6" y="288.4">0</text><text x="75" y="200">40</text><text x="111.6" y="111.6">80</text><text x="200" y="75">120</text><text x="288.4" y="111.6">160</text><text x="325" y="200">200</text><text x="288.4" y="288.4">240</text></g>
<circle cx="200" cy="200" r="98" fill="var(--bg)" stroke="var(--line)"/>
</svg>
<div style="position:absolute;display:flex;flex-direction:column;align-items:center">
<span style="font-family:""" + N1 + """;font-weight:600;font-size:118px;line-height:.9;letter-spacing:-2px;color:{{spColor}}">{{speed}}</span>
<span style="font-family:'Readex Pro',sans-serif;font-size:16px;color:var(--mut)">{{t.kmh}}</span>
</div>
<div style="position:absolute;bottom:24px;display:flex;align-items:center;gap:14px;font-family:'Readex Pro',sans-serif">
<sc-if value="{{over}}" hint-placeholder-val="{{ false }}"><div class="pulse" style="width:46px;height:46px;border-radius:50%;background:#E5484D;display:flex;align-items:center;justify-content:center;color:#fff;font-family:""" + N1 + """;font-weight:600;font-size:19px">{{limit}}</div></sc-if>
<sc-if value="{{under}}" hint-placeholder-val="{{ true }}"><div style="width:46px;height:46px;border-radius:50%;background:#fff;border:5px solid #E5484D;box-sizing:border-box;display:flex;align-items:center;justify-content:center;color:#111;font-family:""" + N1 + """;font-weight:600;font-size:19px">{{limit}}</div></sc-if>
<div dir="{{dir}}" style="display:flex;flex-direction:column"><span style="font-size:12px;color:var(--mut)">{{t.odometer}} · {{t.limit}} {{limit}}</span><span style="font-size:17px">{{odo}} {{t.km}}</span></div>
</div>
</div>
<div style="display:flex;flex-direction:column;gap:16px">
<div style="flex:1;""" + card('padding:18px 20px;display:flex;align-items:center;justify-content:space-between') + """">
<div style="display:flex;flex-direction:column;gap:6px"><span style="font-size:14px;color:var(--mut)">{{t.gforce}}</span><span style="font-family:""" + N1 + """;font-size:56px;font-weight:500;line-height:1">{{gTot}}<span style="font-size:22px;color:var(--mut)"> G</span></span><span style="font-size:13px;color:var(--mut)">{{t.long}} {{gl}} · {{t.lat}} {{gt}}</span></div>
<svg width="112" height="112" viewBox="0 0 112 112" role="img" aria-label="G meter"><circle cx="56" cy="56" r="50" fill="none" stroke="var(--line)"/><circle cx="56" cy="56" r="25" fill="none" stroke="var(--line)"/><path d="M6 56h100M56 6v100" stroke="var(--card2)"/><circle cx="{{gx}}" cy="{{gy}}" r="7" fill="var(--acc)"/></svg>
</div>
<div style="flex:1;""" + card('padding:18px 20px;display:flex;flex-direction:column;justify-content:space-between') + """">
<div style="display:flex;justify-content:space-between;align-items:center;font-size:14px;color:var(--mut)"><span>{{t.trip}}</span><button class="btn" onClick="{{resetTrip}}" style="height:34px;padding:0 14px;border-radius:99px;border:1px solid var(--line);font-size:13px;color:var(--txt)">{{t.reset}}</button></div>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px 16px">
<div style="display:flex;flex-direction:column"><span style="font-size:12px;color:var(--mut)">{{t.distance}}</span><span style="font-family:""" + N1 + """;font-size:32px;font-weight:500;line-height:1.1">{{dist}} <span style="font-size:14px;color:var(--mut)">{{t.km}}</span></span></div>
<div style="display:flex;flex-direction:column"><span style="font-size:12px;color:var(--mut)">{{t.duration}}</span><span style="font-family:""" + N1 + """;font-size:32px;font-weight:500;line-height:1.1">{{dur}}</span></div>
<div style="display:flex;flex-direction:column"><span style="font-size:12px;color:var(--mut)">{{t.avg}}</span><span style="font-family:""" + N1 + """;font-size:32px;font-weight:500;line-height:1.1">{{avg}}</span></div>
<div style="display:flex;flex-direction:column"><span style="font-size:12px;color:var(--mut)">{{t.top}}</span><span style="font-family:""" + N1 + """;font-size:32px;font-weight:500;line-height:1.1">{{vmax}}</span></div>
</div>
</div>
</div>
</div>
<div style="height:104px;display:flex;gap:12px">
<div style="width:440px;flex-shrink:0;border-radius:20px;background:var(--card);border:1px solid var(--line);padding:12px 18px;box-sizing:border-box;display:flex;flex-direction:column;justify-content:center;gap:6px">
""" + bright_widget('br1', N1) + """
</div>
""" + dock_buttons() + """
</div>
</div>"""

# ---------------------------------------------------------------- layout 2 · Cockpit
N2 = "'Rajdhani',sans-serif"
def seg_gauge(mask_id, dash, labels, big, sub, foot, aria):
    return f"""<div style="width:340px;height:100%;position:relative;display:flex;align-items:center;justify-content:center">
<svg width="340" height="340" viewBox="0 0 400 400" role="img" aria-label="{aria}">
<defs><mask id="{mask_id}"><path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" pathLength="240" fill="none" stroke="#fff" stroke-width="40" stroke-dasharray="{dash}"/></mask></defs>
<path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" pathLength="240" fill="none" stroke="var(--card2)" stroke-width="26" stroke-dasharray="3.2 0.8"/>
<path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" pathLength="240" fill="none" stroke="var(--acc)" stroke-width="26" stroke-dasharray="3.2 0.8" mask="url(#{mask_id})"/>
<g font-family="Rajdhani" font-size="18" fill="var(--mut)" text-anchor="middle" dominant-baseline="central">{labels}</g>
</svg>
<div style="position:absolute;display:flex;flex-direction:column;align-items:center">{big}{sub}</div>
<div dir="{{{{dir}}}}" style="position:absolute;bottom:30px;font-size:13px;color:var(--mut)">{foot}</div>
</div>"""

COCKPIT = """<div style="position:absolute;inset:0;box-sizing:border-box;padding:18px 22px;display:flex;flex-direction:column;gap:14px;font-family:'Readex Pro',sans-serif">
""" + TOPBAR.replace('__NUM__', N2) + """
<div dir="ltr" style="flex:1;display:flex;align-items:center;gap:14px;min-height:0">
""" + seg_gauge('m1', '{{spArc}} 400', '<text x="121" y="279">0</text><text x="90" y="200">40</text><text x="121" y="121">80</text><text x="200" y="90">120</text><text x="279" y="121">160</text><text x="310" y="200">200</text><text x="279" y="279">240</text>',
    '<span style="font-family:' + N2 + ';font-weight:700;font-size:96px;line-height:.9;color:{{spColor}}">{{speed}}</span>', '<span style="font-size:14px;color:var(--mut)">{{t.kmh}}</span>',
    '{{t.limit}} <b style="color:#FF5A5F;font-weight:600">{{limit}}</b>', 'speed') + """
<div style="flex:1;height:100%;position:relative;border-radius:24px;overflow:hidden;background:var(--card);border:1px solid var(--line)">
<svg width="100%" height="100%" viewBox="0 0 560 480" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
<g stroke="var(--card2)" stroke-width="10" fill="none" stroke-linecap="round"><path d="M-20 120L600 60M-20 330L600 300M120 -20L160 520M420 -20L380 520"/></g>
<g stroke="var(--line)" stroke-width="4" fill="none"><path d="M-20 220L600 200M260 -20L280 520M-20 420L600 410M40 -20L60 520M500 -20L520 520"/></g>
<path d="M280 520L276 330L272 210L390 200L400 60" fill="none" stroke="var(--acc)" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"/>
<circle cx="276" cy="340" r="22" fill="var(--acc)" opacity=".18"/><path d="M276 322l12 28-12-7-12 7z" fill="var(--txt)"/>
</svg>
<div dir="{{dir}}" style="position:absolute;top:14px;right:14px;left:14px;display:flex;align-items:center;gap:14px;padding:12px 16px;border-radius:16px;background:var(--bg);border:1px solid var(--line)">
<div style="width:46px;height:46px;border-radius:12px;background:var(--acc);display:flex;align-items:center;justify-content:center"><svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#0A0A0A" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 20v-7a3 3 0 0 1 3-3h9M14 6l4 4-4 4"/></svg></div>
<div style="display:flex;flex-direction:column"><span style="font-family:""" + N2 + """;font-weight:600;font-size:24px;line-height:1">{{turnDist}}</span><span style="font-size:14px;color:var(--mut)">{{t.turn}}</span></div>
</div>
<button class="btn" onClick="{{openMaps}}" style="position:absolute;bottom:14px;left:14px;height:40px;padding:0 14px;border-radius:99px;background:var(--bg);border:1px solid var(--line);font-size:13px;color:var(--txt)">{{t.maps}} ↗</button>
<span dir="{{dir}}" style="position:absolute;bottom:24px;right:16px;font-size:12px;color:var(--mut)">{{t.offline}}</span>
</div>
""" + seg_gauge('m2', '{{gDash}}', '<text x="121" y="279">-1</text><text x="200" y="90">0</text><text x="279" y="279">+1</text>',
    '<span style="font-family:' + N2 + ';font-weight:700;font-size:80px;line-height:.9">{{gl}}</span>', '<span style="font-size:14px;color:var(--mut)">G {{t.long}}</span>',
    '{{t.lat}} {{gt}} · {{t.max}} 0.62', 'G') + """
</div>
<div style="height:108px;display:flex;gap:12px">
<div style="flex:1;""" + card('border-radius:18px;padding:14px 18px;display:flex;flex-direction:column;justify-content:space-between') + """"><span style="font-size:13px;color:var(--mut)">{{t.heading}}</span><span style="font-family:""" + N2 + """;font-weight:600;font-size:34px;line-height:1">{{hdg}}° <span style="font-size:14px;color:var(--mut);font-family:'Readex Pro';font-weight:400">{{hdgName}}</span></span></div>
<div style="flex:1;""" + card('border-radius:18px;padding:14px 18px;display:flex;flex-direction:column;justify-content:space-between') + """"><span style="font-size:13px;color:var(--mut)">{{t.qibla}}</span><span style="font-family:""" + N2 + """;font-weight:600;font-size:34px;line-height:1;color:#E8C872">244° <span style="font-size:14px;color:var(--mut);font-family:'Readex Pro';font-weight:400">{{qrel}}</span></span></div>
<div style="flex:1;""" + card('border-radius:18px;padding:14px 18px;display:flex;flex-direction:column;justify-content:space-between') + """"><span style="font-size:13px;color:var(--mut)">{{t.altitude}}</span><span style="font-family:""" + N2 + """;font-weight:600;font-size:34px;line-height:1">{{alt}} <span style="font-size:14px;color:{{gradeColor}}">{{gradeTxt}}</span></span></div>
<button class="btn" onClick="{{resetTrip}}" style="flex:1;""" + card('border-radius:18px;padding:14px 18px;flex-direction:column;align-items:stretch;justify-content:space-between;color:var(--txt)') + """"><span style="font-size:13px;color:var(--mut)">{{t.trip}} · {{t.reset}}</span><span style="font-family:""" + N2 + """;font-weight:600;font-size:34px;line-height:1">{{dist}} <span style="font-size:14px;color:var(--mut);font-family:'Readex Pro';font-weight:400">{{dur}}</span></span></button>
<div style="width:380px;flex-shrink:0;""" + card('border-radius:18px;padding:12px 18px;box-sizing:border-box;display:flex;flex-direction:column;justify-content:center;gap:6px') + """">
""" + bright_widget('br2', N2) + """
</div>
</div>
<div style="height:58px;display:flex;gap:10px">
""" + dock_buttons().replace('class="app"', 'class="app" style="flex-direction:row;border-radius:14px"').replace('width="26" height="26"', 'width="20" height="20"') + """
</div>
</div>"""

# ---------------------------------------------------------------- layout 3 · Calm (IPS)
N3 = "'Outfit',sans-serif"
CALM = """<div style="position:absolute;inset:0;box-sizing:border-box;padding:24px 40px 20px;display:flex;flex-direction:column;gap:16px;font-family:'Tajawal',sans-serif">
<div style="height:44px;display:flex;align-items:center;justify-content:space-between;font-size:16px;color:var(--mut)">
<div style="display:flex;align-items:baseline;gap:12px"><span style="font-family:""" + N3 + """;font-weight:300;font-size:34px;color:var(--txt)">{{clock}}</span><span>{{ampm}} · {{t.dateShort}}</span></div>
<span>{{prName}} <span style="color:var(--acc)">{{prTime}}</span> · {{t.inW}} {{prIn}}</span>
<div style="display:flex;align-items:center;gap:6px"><span style="margin-inline-end:10px">{{sats}} {{t.sats}}</span><button class="btn" onClick="{{setAr}}" style="height:36px;min-width:40px;border-radius:99px;font-size:15px;{{arStyle}}">ع</button><button class="btn" onClick="{{setEn}}" style="height:36px;min-width:40px;border-radius:99px;font-size:14px;{{enStyle}}">EN</button></div>
</div>
<div dir="ltr" style="flex:1;display:flex;gap:28px;min-height:0">
<div style="flex:1;display:flex;flex-direction:column;justify-content:center;gap:10px">
<div style="display:flex;align-items:flex-end;gap:16px"><span style="font-family:""" + N3 + """;font-weight:100;font-size:250px;line-height:.78;letter-spacing:-8px;color:{{spColor}}">{{speed}}</span><span style="font-family:'Tajawal',sans-serif;font-size:22px;color:var(--mut);padding-bottom:12px">{{t.kmh}}</span></div>
<div style="position:relative;height:30px;margin-top:22px">
<div style="position:absolute;left:0;right:0;top:13px;height:4px;border-radius:2px;background:var(--card2)"></div>
<div style="position:absolute;left:0;width:{{spBar}};top:13px;height:4px;border-radius:2px;background:var(--acc)"></div>
<div style="position:absolute;left:{{limPos}};top:2px;width:2px;height:26px;background:#E5484D"></div>
</div>
<div style="display:flex;justify-content:space-between;font-family:""" + N3 + """;font-weight:300;font-size:14px;color:var(--mut)"><span>0</span><span>60</span><span style="color:#E5484D">120</span><span>180</span><span>240</span></div>
</div>
<div dir="{{dir}}" style="width:380px;display:flex;flex-direction:column;gap:16px">
<button class="btn" onClick="{{openMaps}}" style="flex:1;width:100%;border-radius:22px;border:1px solid var(--line);position:relative;overflow:hidden;background:var(--card)">
<svg width="100%" height="100%" viewBox="0 0 380 250" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><g stroke="var(--card2)" stroke-width="6" fill="none"><path d="M-10 80L400 60M-10 180L400 170M90 -10L110 260M290 -10L270 260"/></g><path d="M190 260L186 150L280 140L300 -10" fill="none" stroke="var(--acc)" stroke-width="3"/><circle cx="186" cy="170" r="7" fill="var(--txt)"/></svg>
<span style="position:absolute;bottom:14px;inset-inline-start:16px;font-size:15px;color:var(--txt)">{{t.turn}} · {{turnDist}}</span>
</button>
<div style="height:120px;border-radius:22px;border:1px solid var(--line);background:var(--card);padding:16px 18px;box-sizing:border-box;display:flex;align-items:center;gap:14px">
<button class="btn" onClick="{{openMusic}}" aria-label="{{t.music}}" style="width:60px;height:60px;border-radius:14px;background:var(--card2);color:var(--acc)">""" + IC['music'] + """</button>
<div style="flex:1;display:flex;flex-direction:column;gap:2px;min-width:0"><span style="font-size:17px">{{track}}</span><span style="font-size:14px;color:var(--mut)">{{artist}}</span><div style="height:3px;border-radius:2px;background:var(--line);margin-top:8px;overflow:hidden"><div style="height:100%;background:var(--acc);width:{{mPct}}"></div></div></div>
<button class="btn" onClick="{{togglePlay}}" aria-label="play" style="width:52px;height:52px;border-radius:50%;border:1px solid var(--acc);color:var(--acc)"><sc-if value="{{mplay}}" hint-placeholder-val="{{ true }}">""" + PAUSE + """</sc-if><sc-if value="{{mpause}}" hint-placeholder-val="{{ false }}">""" + PLAY + """</sc-if></button>
</div>
</div>
</div>
<div style="height:76px;display:flex;align-items:center;border-top:1px solid var(--line);padding-top:12px">
<div style="flex:1;display:flex;flex-direction:column;gap:2px"><span style="font-size:13px;color:var(--mut)">{{t.heading}}</span><span style="font-family:""" + N3 + """;font-weight:200;font-size:28px">{{hdg}}° <span style="font-size:13px;color:var(--mut)">{{hdgName}}</span></span></div>
<div style="flex:1;display:flex;flex-direction:column;gap:2px;border-inline-start:1px solid var(--line);padding-inline-start:18px"><span style="font-size:13px;color:var(--mut)">{{t.qibla}}</span><span style="font-family:""" + N3 + """;font-weight:200;font-size:28px;color:var(--acc)">244° <span style="font-size:13px;color:var(--mut)">{{qrel}}</span></span></div>
<div style="flex:1;display:flex;flex-direction:column;gap:2px;border-inline-start:1px solid var(--line);padding-inline-start:18px"><span style="font-size:13px;color:var(--mut)">{{t.altitude}}</span><span style="font-family:""" + N3 + """;font-weight:200;font-size:28px">{{alt}} <span style="font-size:13px;color:{{gradeColor}}">{{gradeTxt}}</span></span></div>
<div style="flex:1;display:flex;flex-direction:column;gap:2px;border-inline-start:1px solid var(--line);padding-inline-start:18px"><span style="font-size:13px;color:var(--mut)">{{t.gforce}}</span><span style="font-family:""" + N3 + """;font-weight:200;font-size:28px">{{gTot}} G</span></div>
<button class="btn" onClick="{{resetTrip}}" style="flex:1;flex-direction:column;align-items:flex-start;gap:2px;border-inline-start:1px solid var(--line);padding-inline-start:18px;color:var(--txt)"><span style="font-size:13px;color:var(--mut)">{{t.trip}} · {{t.reset}}</span><span style="font-family:""" + N3 + """;font-weight:200;font-size:28px">{{dist}} <span style="font-size:13px;color:var(--mut)">{{t.km}}</span></span></button>
</div>
<div style="height:64px;display:flex;align-items:center;gap:16px">
<div style="width:420px;flex-shrink:0;display:flex;flex-direction:column">""" + bright_widget('br3', N3).replace('style="--p:{{bPct}}"', 'style="--p:{{bPct}};height:24px"') + """</div>
<div style="flex:1;display:flex;gap:8px;height:52px">""" + dock_buttons().replace('class="app"', 'class="app" style="flex-direction:row;border-radius:14px;background:transparent"').replace('width="26" height="26"', 'width="18" height="18"') + """</div>
</div>
</div>"""

# ---------------------------------------------------------------- layout 4 · Split
IC20 = {k: v.replace('width="26" height="26"', 'width="20" height="20"') for k, v in IC.items()}
SPLITDOCK = '\n'.join('<button class="app" onClick="{{open' + n + '}}" style="flex-direction:row;border-radius:14px;background:var(--bg)">' + IC20[k] + '{{t.' + k + '}}</button>'
                       for k, n in [('phone', 'Phone'), ('music', 'Music'), ('apps', 'Apps'), ('settings', 'Settings')])
N4 = "'Saira Condensed',sans-serif"
SPLIT = """<div dir="ltr" style="position:absolute;inset:0;box-sizing:border-box;padding:16px;display:flex;gap:16px;font-family:'IBM Plex Sans Arabic',sans-serif">
<div dir="{{dir}}" style="width:392px;flex-shrink:0;display:flex;flex-direction:column;gap:12px">
<div style="display:flex;align-items:center;justify-content:space-between;height:44px;padding:0 4px">
<span style="font-family:""" + N4 + """;font-weight:500;font-size:34px">{{clock}} <span style="font-family:'IBM Plex Sans Arabic';font-size:14px;color:var(--mut)">{{ampm}}</span></span>
<span style="font-size:13px;color:var(--mut)">{{prName}} {{prTime}} · {{t.inW}} {{prIn}}</span>
<div style="display:flex;gap:2px"><button class="btn" onClick="{{setAr}}" style="height:34px;min-width:36px;border-radius:8px;{{arStyle}}">ع</button><button class="btn" onClick="{{setEn}}" style="height:34px;min-width:36px;border-radius:8px;font-size:13px;{{enStyle}}">EN</button></div>
</div>
<div dir="ltr" style="height:222px;border-radius:22px;background:var(--card);border:1px solid var(--line);position:relative;display:flex;align-items:center;justify-content:center;overflow:hidden">
<svg width="250" height="250" viewBox="0 0 400 400" style="position:absolute;top:6px" aria-hidden="true">
<path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" fill="none" stroke="var(--card2)" stroke-width="16" stroke-linecap="round"/>
<path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" pathLength="240" fill="none" stroke="var(--acc)" stroke-width="16" stroke-linecap="round" stroke-dasharray="{{spArc}} 400"/>
<rect x="196" y="20" width="8" height="26" rx="3" fill="#FF5A5F"/>
</svg>
<div style="position:relative;display:flex;flex-direction:column;align-items:center;margin-top:4px"><span style="font-family:""" + N4 + """;font-weight:600;font-size:84px;line-height:.85;color:{{spColor}}">{{speed}}</span><span dir="{{dir}}" style="font-size:13px;color:var(--mut)">{{t.kmh}} · {{t.limit}} {{limit}}</span></div>
</div>
<div style="border-radius:18px;background:var(--acc);color:#0A0A0A;padding:12px 16px;display:flex;align-items:center;gap:12px">
<svg width="34" height="34" viewBox="0 0 24 24" fill="none" stroke="#0A0A0A" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 20v-7a3 3 0 0 1 3-3h9M14 6l4 4-4 4"/></svg>
<div style="display:flex;flex-direction:column"><span style="font-family:""" + N4 + """;font-weight:600;font-size:26px;line-height:1">{{turnDist}}</span><span style="font-size:14px">{{t.turn}}</span></div>
</div>
<div style="flex:1;display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px">
<div style=""" + '"' + card('border-radius:16px;padding:10px 14px;display:flex;flex-direction:column;justify-content:center') + """"><span style="font-size:12px;color:var(--mut)">{{t.heading}}</span><span style="font-family:""" + N4 + """;font-size:28px;font-weight:500;line-height:1.1">{{hdg}}° <span style="font-family:'IBM Plex Sans Arabic';font-size:12px;color:var(--mut)">{{hdgName}}</span></span></div>
<div style=""" + '"' + card('border-radius:16px;padding:10px 14px;display:flex;flex-direction:column;justify-content:center') + """"><span style="font-size:12px;color:var(--mut)">{{t.qibla}}</span><span style="font-family:""" + N4 + """;font-size:28px;font-weight:500;line-height:1.1;color:#E8C872">244° <span style="font-family:'IBM Plex Sans Arabic';font-size:12px;color:var(--mut)">{{qrel}}</span></span></div>
<div style=""" + '"' + card('border-radius:16px;padding:10px 14px;display:flex;flex-direction:column;justify-content:center') + """"><span style="font-size:12px;color:var(--mut)">{{t.altitude}} · {{t.gforce}}</span><span style="font-family:""" + N4 + """;font-size:28px;font-weight:500;line-height:1.1">{{alt}} <span style="font-family:'IBM Plex Sans Arabic';font-size:12px;color:{{gradeColor}}">{{gradeTxt}}</span> <span style="font-size:18px;color:var(--mut)">{{gTot}}G</span></span></div>
<button class="btn" onClick="{{resetTrip}}" style=""" + '"' + card('border-radius:16px;padding:10px 14px;flex-direction:column;align-items:stretch;justify-content:center;color:var(--txt)') + """"><span style="font-size:12px;color:var(--mut)">{{t.trip}} · {{t.reset}}</span><span style="font-family:""" + N4 + """;font-size:28px;font-weight:500;line-height:1.1">{{dist}} <span style="font-family:'IBM Plex Sans Arabic';font-size:12px;color:var(--mut)">{{t.km}} · {{dur}}</span></span></button>
</div>
<div style=""" + '"' + card('border-radius:18px;padding:10px 16px;display:flex;flex-direction:column;gap:2px') + """">
""" + bright_widget('br4', N4) + """
</div>
</div>
<div style="flex:1;border-radius:24px;overflow:hidden;position:relative;background:var(--card);border:1px solid var(--line)">
<svg width="100%" height="100%" viewBox="0 0 840 690" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
<g stroke="var(--card2)" stroke-width="16" fill="none" stroke-linecap="round"><path d="M-20 200L860 150M-20 520L860 480M220 -20L260 710M620 -20L580 710"/></g>
<g stroke="var(--line)" stroke-width="6" fill="none"><path d="M-20 340L860 320M420 -20L440 710M-20 640L860 630M80 -20L110 710M760 -20L780 710"/></g>
<path d="M440 710L432 500L426 330L600 318L616 120" fill="none" stroke="var(--acc)" stroke-width="10" stroke-linecap="round" stroke-linejoin="round"/>
<circle cx="432" cy="520" r="30" fill="var(--acc)" opacity=".18"/><path d="M432 496l16 38-16-9-16 9z" fill="var(--txt)"/>
</svg>
<div dir="{{dir}}" style="position:absolute;top:14px;inset-inline-end:14px;display:flex;gap:4px;padding:4px;border-radius:14px;background:var(--bg);border:1px solid var(--line)">
<button class="btn" onClick="{{setTabCar}}" style="height:40px;padding:0 16px;border-radius:10px;font-size:14px;color:var(--mut);{{tabCar}}">CarPlay</button>
<button class="btn" onClick="{{setTabG}}" style="height:40px;padding:0 16px;border-radius:10px;font-size:14px;color:var(--mut);{{tabG}}">{{t.gmaps}}</button>
<button class="btn" onClick="{{setTabAA}}" style="height:40px;padding:0 16px;border-radius:10px;font-size:14px;color:var(--mut);{{tabAA}}">Android Auto</button>
</div>
<div dir="{{dir}}" style="position:absolute;top:22px;inset-inline-start:18px;font-size:13px;color:var(--mut)">{{tabName}} · {{t.sim}}</div>
<div dir="{{dir}}" style="position:absolute;bottom:14px;right:14px;left:14px;display:flex;gap:10px;height:56px">
""" + SPLITDOCK + """
</div>
</div>
</div>"""


# ---------------------------------------------------------------- layout 5 · Classic (analog needles)
import math
N5 = "'Barlow Condensed',sans-serif"
def dial_ticks(r1, r2, r3, step, major, maxv, lab_font, lab_size):
    out = []
    for val in range(0, maxv + 1, step):
        a = math.radians(135 + val / maxv * 270)
        big = val % major == 0
        ri = r2 if big else r1
        out.append(f'<line x1="{200 + ri * math.cos(a):.1f}" y1="{200 + ri * math.sin(a):.1f}" x2="{200 + r3 * math.cos(a):.1f}" y2="{200 + r3 * math.sin(a):.1f}" stroke="{"var(--txt)" if big else "var(--mut)"}" stroke-width="{3 if big else 1.5}"/>')
        if big:
            rl = r2 - 22
            out.append(f'<text x="{200 + rl * math.cos(a):.1f}" y="{200 + rl * math.sin(a):.1f}" font-family="{lab_font}" font-size="{lab_size}" fill="var(--txt)" text-anchor="middle" dominant-baseline="central">{val}</text>')
    return ''.join(out)

def rose_ticks():
    out = []
    for d in range(0, 360, 10):
        a = math.radians(d - 90)
        big = d % 30 == 0
        r1 = 160 if big else 168
        out.append(f'<line x1="{200 + r1 * math.cos(a):.1f}" y1="{200 + r1 * math.sin(a):.1f}" x2="{200 + 180 * math.cos(a):.1f}" y2="{200 + 180 * math.sin(a):.1f}" stroke="{"var(--txt)" if big else "var(--mut)"}" stroke-width="{2.5 if big else 1.2}"/>')
    for d, lab in [(0, 'N'), (90, 'E'), (180, 'S'), (270, 'W')]:
        a = math.radians(d - 90)
        out.append(f'<text x="{200 + 135 * math.cos(a):.1f}" y="{200 + 135 * math.sin(a):.1f}" font-family="Barlow Condensed" font-size="30" font-weight="600" fill="{"var(--acc)" if d == 0 else "var(--txt)"}" text-anchor="middle" dominant-baseline="central">{lab}</text>')
    return ''.join(out)

red_a1, red_a2 = math.radians(135 + 120 / 240 * 270), math.radians(135 + 270)
RED = f'<path d="M{200 + 182 * math.cos(red_a1):.1f} {200 + 182 * math.sin(red_a1):.1f}A182 182 0 0 1 {200 + 182 * math.cos(red_a2):.1f} {200 + 182 * math.sin(red_a2):.1f}" fill="none" stroke="#E5484D" stroke-width="6" opacity=".8"/>'

CLASSIC = """<div style="position:absolute;inset:0;box-sizing:border-box;padding:20px 26px;display:flex;flex-direction:column;gap:14px;font-family:'Noto Kufi Arabic',sans-serif">
""" + TOPBAR.replace('__NUM__', N5) + """
<div dir="ltr" style="flex:1;display:flex;align-items:center;justify-content:space-between;min-height:0">
<div style="position:relative;width:430px;height:430px">
<svg width="430" height="430" viewBox="0 0 400 400" role="img" aria-label="speed dial">
<circle cx="200" cy="200" r="196" fill="var(--card)" stroke="var(--line)" stroke-width="2"/>
<circle cx="200" cy="200" r="188" fill="none" stroke="var(--card2)" stroke-width="6"/>
""" + RED + dial_ticks(168, 160, 182, 10, 20, 240, 'Barlow Condensed', 22) + """
<g transform="rotate({{spDeg}} 200 200)"><path d="M182 200L200 194L352 199.2L352 200.8L200 206Z" fill="var(--acc)"/><path d="M200 196L150 198L150 202L200 204Z" fill="var(--mut)"/></g>
<circle cx="200" cy="200" r="16" fill="var(--card2)" stroke="var(--acc)" stroke-width="3"/>
</svg>
<div style="position:absolute;left:0;right:0;bottom:78px;display:flex;flex-direction:column;align-items:center"><span style="font-family:""" + N5 + """;font-size:46px;font-weight:600;line-height:1;color:{{spColor}}">{{speed}}</span><span dir="{{dir}}" style="font-size:13px;color:var(--mut)">{{t.kmh}}</span></div>
</div>
<div dir="{{dir}}" style="flex:1;max-width:300px;display:flex;flex-direction:column;gap:12px">
<div style="border-radius:18px;background:var(--card);border:1px solid var(--line);padding:14px 18px;display:flex;flex-direction:column;gap:4px"><span style="font-size:13px;color:var(--mut)">{{t.trip}}</span><span style="font-family:""" + N5 + """;font-size:40px;font-weight:600;line-height:1">{{dist}} <span style="font-size:15px;color:var(--mut)">{{t.km}}</span></span><span style="font-size:13px;color:var(--mut)">{{dur}} · {{t.avg}} {{avg}} · {{t.top}} {{vmax}}</span></div>
<div style="border-radius:18px;background:var(--card);border:1px solid var(--line);padding:14px 18px;display:flex;flex-direction:column;gap:4px"><span style="font-size:13px;color:var(--mut)">{{t.altitude}}</span><span style="font-family:""" + N5 + """;font-size:40px;font-weight:600;line-height:1">{{alt}} <span style="font-size:15px;color:{{gradeColor}}">{{gradeTxt}}</span></span>
<svg width="100%" height="40" viewBox="0 0 290 54" preserveAspectRatio="none" aria-hidden="true"><path d="{{spark}}" fill="none" stroke="var(--acc)" stroke-width="2"/></svg></div>
<div style="border-radius:18px;background:var(--card);border:1px solid var(--line);padding:14px 18px;display:flex;justify-content:space-between;align-items:center"><span style="font-size:13px;color:var(--mut)">{{t.gforce}}</span><span style="font-family:""" + N5 + """;font-size:34px;font-weight:600">{{gTot}} G</span></div>
<button class="btn" onClick="{{resetTrip}}" style="height:44px;border-radius:14px;border:1px solid var(--line);color:var(--txt);font-size:14px">{{t.reset}} · {{t.trip}}</button>
</div>
<div style="position:relative;width:430px;height:430px">
<svg width="430" height="430" viewBox="0 0 400 400" role="img" aria-label="compass dial">
<circle cx="200" cy="200" r="196" fill="var(--card)" stroke="var(--line)" stroke-width="2"/>
<circle cx="200" cy="200" r="188" fill="none" stroke="var(--card2)" stroke-width="6"/>
<g transform="{{roseDeg}}">""" + rose_ticks() + """<g transform="rotate(244 200 200)"><path d="M200 22l9 16h-18z" fill="#E8C872"/></g></g>
<path d="M200 6l10 18h-20z" fill="var(--acc)"/>
<path d="M200 150l18 60-18-12-18 12z" fill="var(--acc)"/>
</svg>
<div style="position:absolute;left:0;right:0;bottom:78px;display:flex;flex-direction:column;align-items:center"><span style="font-family:""" + N5 + """;font-size:46px;font-weight:600;line-height:1">{{hdg}}°</span><span dir="{{dir}}" style="font-size:13px;color:var(--mut)">{{hdgName}} · <span style="color:#E8C872">{{t.qibla}} {{qrel}}</span></span></div>
</div>
</div>
<div style="height:96px;display:flex;gap:12px">
<div style="width:430px;flex-shrink:0;border-radius:20px;background:var(--card);border:1px solid var(--line);padding:10px 18px;box-sizing:border-box;display:flex;flex-direction:column;justify-content:center;gap:4px">
""" + bright_widget('br5', N5) + """
</div>
""" + dock_buttons() + """
</div>
</div>"""

# ---------------------------------------------------------------- layout 6 · HUD
N6 = "'Rajdhani',sans-serif"
def speed_tape():
    o = []
    for val in range(0, 261, 5):
        y = 200 - val * 6
        big = val % 20 == 0
        o.append(f'<line x1="{70 if big else 86}" y1="{y}" x2="100" y2="{y}" stroke="var(--acc)" stroke-width="{2 if big else 1}"/>')
        if big:
            o.append(f'<text x="60" y="{y}" font-family="Rajdhani" font-size="20" font-weight="600" fill="var(--acc)" text-anchor="end" dominant-baseline="central">{val}</text>')
    return ''.join(o)
def alt_tape():
    o = []
    for val in range(500, 761, 10):
        y = 200 - (val - 500) * 3
        big = val % 50 == 0
        o.append(f'<line x1="20" y1="{y}" x2="{50 if big else 34}" y2="{y}" stroke="var(--acc)" stroke-width="{2 if big else 1}"/>')
        if big:
            o.append(f'<text x="60" y="{y}" font-family="Rajdhani" font-size="20" font-weight="600" fill="var(--acc)" dominant-baseline="central">{val}</text>')
    return ''.join(o)
def hdg_tape():
    o = []
    for h in range(-90, 451, 10):
        x = 300 + h * 4
        big = h % 30 == 0
        o.append(f'<line x1="{x}" y1="{40 if big else 48}" x2="{x}" y2="58" stroke="var(--acc)" stroke-width="{2 if big else 1}"/>')
        if big:
            lab = {0: 'N', 90: 'E', 180: 'S', 270: 'W'}.get(h % 360, f'{h % 360:03d}')
            o.append(f'<text x="{x}" y="22" font-family="Rajdhani" font-size="20" font-weight="600" fill="var(--acc)" text-anchor="middle">{lab}</text>')
    return ''.join(o)
def ladder():
    o = ['<path d="M-400 180H1000" stroke="var(--acc)" stroke-width="2.5"/>']
    for k in (-2, -1, 1, 2):
        y = 180 - k * 40
        w = 70 if abs(k) == 1 else 110
        dash = '' if k > 0 else ' stroke-dasharray="8 6"'
        o.append(f'<path d="M{300 - 60 - w} {y}H{300 - 60}M{300 + 60} {y}H{300 + 60 + w}" stroke="var(--acc)" stroke-width="2"{dash}/>')
    return ''.join(o)

HUD = """<div style="position:absolute;inset:0;box-sizing:border-box;padding:18px 24px;display:flex;flex-direction:column;gap:10px;font-family:'IBM Plex Sans Arabic',sans-serif;background:radial-gradient(800px 420px at 50% 42%,color-mix(in srgb,var(--acc) 7%,var(--bg)) 0%,var(--bg) 70%)">
<div style="height:44px;display:flex;align-items:center;justify-content:space-between;font-family:""" + N6 + """;color:var(--acc)">
<span style="font-size:30px;font-weight:600">{{clock}} <span style="font-size:15px">{{ampm}}</span></span>
<span dir="{{dir}}" style="font-family:'IBM Plex Sans Arabic';font-size:14px;color:var(--mut)">{{prName}} {{prTime}} · {{t.inW}} {{prIn}} · {{sats}} {{t.sats}}</span>
<div style="display:flex;gap:4px"><button class="btn" onClick="{{setAr}}" style="height:34px;min-width:40px;border-radius:6px;border:1px solid var(--acc);color:var(--acc);{{arStyle}}">ع</button><button class="btn" onClick="{{setEn}}" style="height:34px;min-width:40px;border-radius:6px;border:1px solid var(--acc);font-family:Rajdhani;{{enStyle}}">EN</button></div>
</div>
<div dir="ltr" style="display:flex;justify-content:center"><svg width="600" height="64" viewBox="0 0 600 64" role="img" aria-label="heading tape"><defs><clipPath id="ch"><rect width="600" height="64"/></clipPath></defs><g clip-path="url(#ch)"><g transform="{{tapeH}}">""" + hdg_tape() + """</g></g><rect x="268" y="0" width="64" height="30" rx="4" fill="var(--bg)" stroke="var(--acc)" stroke-width="2"/><text x="300" y="21" font-family="Rajdhani" font-size="22" font-weight="700" fill="var(--txt)" text-anchor="middle">{{hdg}}</text></svg></div>
<div dir="ltr" style="flex:1;display:flex;align-items:center;justify-content:space-between;min-height:0">
<svg width="150" height="400" viewBox="0 0 150 400" role="img" aria-label="speed tape"><defs><clipPath id="cs"><rect width="150" height="400"/></clipPath></defs><g clip-path="url(#cs)" opacity=".85"><g transform="{{tapeV}}">""" + speed_tape() + """</g></g>
<path d="M0 176H104L120 200L104 224H0Z" fill="var(--bg)" stroke="var(--acc)" stroke-width="2"/><text x="56" y="201" font-family="Rajdhani" font-size="36" font-weight="700" fill="{{spColor}}" text-anchor="middle" dominant-baseline="central">{{speed}}</text></svg>
<div style="position:relative;width:600px;height:360px">
<svg width="600" height="360" viewBox="0 0 600 360" role="img" aria-label="horizon"><defs><clipPath id="cz"><rect x="20" y="10" width="560" height="340" rx="20"/></clipPath></defs>
<g clip-path="url(#cz)" opacity=".9"><g transform="{{horizon}}">""" + ladder() + """</g></g>
<path d="M230 180H280L300 200L320 180H370" fill="none" stroke="var(--txt)" stroke-width="4" stroke-linejoin="round"/><circle cx="300" cy="180" r="4" fill="var(--txt)"/>
<g fill="none" stroke="var(--acc)" stroke-width="2" opacity=".6"><path d="M20 50V10H60M540 10H580V50M580 310V350H540M60 350H20V310"/></g></svg>
<div dir="{{dir}}" style="position:absolute;left:0;right:0;bottom:24px;display:flex;justify-content:center;gap:36px;font-family:""" + N6 + """;font-size:20px;color:var(--acc)"><span>G {{gTot}}</span><span>{{t.pitch}} {{gradeTxt}}</span><span>{{t.trip}} {{dist}} {{t.km}}</span><span style="color:#E8C872">{{t.qibla}} {{qrel}}</span></div>
<div dir="{{dir}}" style="position:absolute;left:0;right:0;top:22px;display:flex;justify-content:center;font-size:14px;color:var(--mut)">{{t.limit}} {{limit}} · {{t.turn}} · {{turnDist}}</div>
</div>
<svg width="150" height="400" viewBox="0 0 150 400" role="img" aria-label="altitude tape"><defs><clipPath id="ca"><rect width="150" height="400"/></clipPath></defs><g clip-path="url(#ca)" opacity=".85"><g transform="{{tapeA}}">""" + alt_tape() + """</g></g>
<path d="M150 176H46L30 200L46 224H150Z" fill="var(--bg)" stroke="var(--acc)" stroke-width="2"/><text x="96" y="201" font-family="Rajdhani" font-size="32" font-weight="700" fill="var(--txt)" text-anchor="middle" dominant-baseline="central">{{alt}}</text></svg>
</div>
<div style="height:64px;display:flex;gap:10px">
<div style="width:400px;flex-shrink:0;border-radius:12px;border:1px solid color-mix(in srgb,var(--acc) 40%,transparent);padding:4px 14px;box-sizing:border-box;display:flex;flex-direction:column;justify-content:center">""" + bright_widget('br6', N6).replace('font-size:15px">{{t.brightness}}', 'font-size:13px">{{t.brightness}}') + """</div>
""" + dock_buttons().replace('class="app"', 'class="app" style="flex-direction:row;border-radius:12px;background:transparent;border-color:color-mix(in srgb,var(--acc) 40%,transparent);color:var(--acc)"').replace('width="26" height="26"', 'width="18" height="18"') + """
</div>
</div>"""

# ---------------------------------------------------------------- layout 7 · Widgets
N7 = "'Readex Pro',sans-serif"
def tile(extra=''):
    return 'border-radius:26px;background:var(--card);border:1px solid var(--line);padding:18px 20px;box-sizing:border-box;' + extra
WIDGETS = """<div style="position:absolute;inset:0;box-sizing:border-box;padding:18px 22px;display:flex;flex-direction:column;gap:14px;font-family:'Readex Pro',sans-serif">
""" + TOPBAR.replace('__NUM__', N7) + """
<div style="flex:1;display:grid;grid-template-columns:repeat(4,minmax(0,1fr));grid-template-rows:repeat(2,minmax(0,1fr));gap:14px;min-height:0">
<div dir="ltr" style=\"""" + tile('position:relative;display:flex;align-items:center;justify-content:center') + """\">
<svg width="230" height="230" viewBox="0 0 400 400" style="position:absolute" aria-hidden="true"><path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" fill="none" stroke="var(--card2)" stroke-width="26" stroke-linecap="round"/><path d="M79.8 320.2A170 170 0 1 1 320.2 320.2" pathLength="240" fill="none" stroke="var(--acc)" stroke-width="26" stroke-linecap="round" stroke-dasharray="{{spArc}} 400"/></svg>
<div style="position:relative;display:flex;flex-direction:column;align-items:center"><span style="font-size:70px;font-weight:500;line-height:1;color:{{spColor}}">{{speed}}</span><span dir="{{dir}}" style="font-size:14px;color:var(--mut)">{{t.kmh}} · {{t.limit}} {{limit}}</span></div>
</div>
<button class="btn" onClick="{{openMaps}}" style=\"""" + tile('grid-column:span 2;position:relative;overflow:hidden;padding:0;align-items:stretch;color:var(--txt)') + """\">
<svg width="100%" height="100%" viewBox="0 0 600 260" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><rect width="600" height="260" fill="var(--card2)"/><g stroke="var(--card)" stroke-width="14" fill="none"><path d="M-10 70L610 40M-10 200L610 190M150 -10L170 270M440 -10L420 270"/></g><path d="M300 270L296 180L292 120L430 112L440 -10" fill="none" stroke="var(--acc)" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"/><circle cx="296" cy="190" r="10" fill="var(--txt)"/></svg>
<div dir="{{dir}}" style="position:absolute;inset-inline-start:16px;bottom:16px;display:flex;align-items:center;gap:12px;padding:10px 14px;border-radius:16px;background:var(--card)"><span style="width:40px;height:40px;border-radius:12px;background:var(--acc);display:flex;align-items:center;justify-content:center"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#0A0A0A" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 20v-7a3 3 0 0 1 3-3h9M14 6l4 4-4 4"/></svg></span><span style="display:flex;flex-direction:column;align-items:flex-start"><b style="font-size:20px;font-weight:600">{{turnDist}}</b><span style="font-size:13px;color:var(--mut)">{{t.turn}}</span></span></div>
</button>
<div style=\"""" + tile('display:flex;flex-direction:column;gap:6px') + """\"><span style="font-size:14px;color:var(--mut)">{{t.prayersT}}</span>
<sc-for list="{{prayers}}" as="p" hint-placeholder-count="5"><div style="display:flex;justify-content:space-between;padding:5px 10px;border-radius:10px;font-size:15px;{{p.st}}"><span>{{p.name}}</span><span>{{p.time}}</span></div></sc-for></div>
<div style=\"""" + tile('display:flex;align-items:center;justify-content:space-between') + """\"><div style="display:flex;flex-direction:column;gap:2px"><span style="font-size:14px;color:var(--mut)">{{t.heading}}</span><span style="font-size:44px;font-weight:500;line-height:1">{{hdg}}°</span><span style="font-size:13px;color:var(--mut)">{{hdgName}}</span><span style="font-size:13px;color:#C9A44C">{{t.qibla}} {{qrel}}</span></div>
<svg width="112" height="112" viewBox="0 0 112 112" aria-hidden="true"><g transform="{{rose}}"><circle cx="56" cy="56" r="50" fill="none" stroke="var(--line)" stroke-width="2"/><text x="56" y="18" text-anchor="middle" font-size="12" fill="var(--acc)" font-family="Readex Pro">N</text></g><circle cx="{{qx}}" cy="{{qy}}" r="6" fill="#E8C872"/><path d="M56 32l9 30-9-6-9 6z" fill="var(--acc)"/></svg></div>
<div style=\"""" + tile('display:flex;flex-direction:column;justify-content:space-between') + """\"><div style="display:flex;justify-content:space-between;align-items:center"><span style="font-size:14px;color:var(--mut)">{{t.trip}}</span><button class="btn" onClick="{{resetTrip}}" style="height:32px;padding:0 12px;border-radius:99px;background:var(--card2);font-size:13px;color:var(--txt)">{{t.reset}}</button></div>
<span style="font-size:44px;font-weight:500;line-height:1">{{dist}} <span style="font-size:16px;color:var(--mut)">{{t.km}}</span></span><span style="font-size:13px;color:var(--mut)">{{dur}} · {{t.avg}} {{avg}} · {{alt}} {{t.m}} {{gradeTxt}}</span></div>
<div style=\"""" + tile('display:flex;flex-direction:column;justify-content:space-between') + """\"><div style="display:flex;align-items:center;gap:12px"><button class="btn" onClick="{{openMusic}}" aria-label="{{t.music}}" style="width:52px;height:52px;border-radius:14px;background:var(--card2);color:var(--acc)">""" + IC['music'] + """</button><span style="display:flex;flex-direction:column;min-width:0"><span style="font-size:16px">{{track}}</span><span style="font-size:13px;color:var(--mut)">{{artist}}</span></span></div>
<div style="height:4px;border-radius:2px;background:var(--line);overflow:hidden"><div style="height:100%;background:var(--acc);width:{{mPct}}"></div></div>
<div style="display:flex;justify-content:center;gap:12px"><button class="btn" onClick="{{prevTrack}}" aria-label="prev" style="width:46px;height:46px;border-radius:50%;background:var(--card2);color:var(--txt)">""" + PREV + """</button><button class="btn" onClick="{{togglePlay}}" aria-label="play" style="width:52px;height:52px;border-radius:50%;background:var(--acc);color:#0A0A0A"><sc-if value="{{mplay}}" hint-placeholder-val="{{ true }}">""" + PAUSE + """</sc-if><sc-if value="{{mpause}}" hint-placeholder-val="{{ false }}">""" + PLAY + """</sc-if></button><button class="btn" onClick="{{nextTrack}}" aria-label="next" style="width:46px;height:46px;border-radius:50%;background:var(--card2);color:var(--txt)">""" + NEXT + """</button></div></div>
<div style=\"""" + tile('display:flex;flex-direction:column;justify-content:center;gap:8px') + """\">""" + bright_widget('br7', N7).replace('<button class="btn" onClick="{{toggleAuto}}"', '</div><div style="display:flex"><button class="btn" onClick="{{toggleAuto}}"', 1) + """</div>
</div>
<div style="height:62px;display:flex;gap:10px">
""" + dock_buttons().replace('class="app"', 'class="app" style="flex-direction:row;border-radius:18px"').replace('width="26" height="26"', 'width="20" height="20"') + """
</div>
</div>"""

# ---------------------------------------------------------------- layout 8 · Rally
N8 = "'Orbitron',sans-serif"
RALLY = """<div style="position:absolute;inset:0;box-sizing:border-box;padding:18px 24px;display:flex;flex-direction:column;gap:14px;font-family:'Tajawal',sans-serif">
<div style="height:44px;display:flex;align-items:center;justify-content:space-between">
<span style="font-family:""" + N8 + """;font-size:26px;font-weight:600">{{clock}} <span style="font-family:Tajawal;font-size:14px;color:var(--mut)">{{ampm}} · {{t.dateShort}}</span></span>
<span style="font-size:15px;color:var(--mut)">{{prName}} {{prTime}} · {{t.inW}} {{prIn}}</span>
<div style="display:flex;gap:4px;align-items:center"><span style="font-size:14px;color:var(--mut);margin-inline-end:8px">{{sats}} {{t.sats}}</span><button class="btn" onClick="{{setAr}}" style="height:36px;min-width:42px;border-radius:8px;{{arStyle}}">ع</button><button class="btn" onClick="{{setEn}}" style="height:36px;min-width:42px;border-radius:8px;{{enStyle}}">EN</button></div>
</div>
<div dir="ltr" style="height:120px;display:flex;flex-direction:column;justify-content:flex-end;gap:6px">
<div style="display:flex;align-items:flex-end;gap:4px;height:104px"><sc-for list="{{segs}}" as="sg" hint-placeholder-count="48"><div style="flex:1;border-radius:3px;{{sg.st}}"></div></sc-for></div>
<div style="display:flex;justify-content:space-between;font-family:""" + N8 + """;font-size:12px;color:var(--mut)"><span>0</span><span>40</span><span>80</span><span>120</span><span>160</span><span>200</span><span>240</span></div>
</div>
<div style="flex:1;display:grid;grid-template-columns:300px minmax(0,1fr) 300px;gap:16px;min-height:0">
<div style="display:flex;flex-direction:column;gap:12px">
<div style="flex:1;border-radius:20px;background:var(--card);border:1px solid var(--line);padding:16px 18px;display:flex;flex-direction:column;justify-content:space-between"><span style="font-size:14px;color:var(--mut)">{{t.t0100}}</span>
<span style="font-family:""" + N8 + """;font-size:44px;font-weight:700;line-height:1;color:var(--acc)">{{runTxt}}<span style="font-size:16px"> s</span></span>
<span style="font-size:14px;color:var(--mut)">{{t.last}} <b style="font-family:""" + N8 + """;color:var(--txt);font-weight:500">{{bestTxt}} s</b></span></div>
<div style="flex:1;border-radius:20px;background:var(--card);border:1px solid var(--line);padding:16px 18px;display:flex;align-items:center;justify-content:space-between"><div style="display:flex;flex-direction:column;gap:4px"><span style="font-size:14px;color:var(--mut)">{{t.gforce}}</span><span style="font-family:""" + N8 + """;font-size:34px;font-weight:700">{{gTot}}</span><span style="font-size:13px;color:var(--mut)">{{t.long}} {{gl}} · {{t.lat}} {{gt}}</span></div>
<svg width="96" height="96" viewBox="0 0 112 112" aria-hidden="true"><circle cx="56" cy="56" r="50" fill="none" stroke="var(--line)"/><circle cx="56" cy="56" r="25" fill="none" stroke="var(--line)"/><circle cx="{{gx}}" cy="{{gy}}" r="8" fill="var(--acc)"/></svg></div>
</div>
<div dir="ltr" style="display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px">
<span style="font-family:""" + N8 + """;font-size:170px;font-weight:800;line-height:.9;color:{{spColor}}">{{speed}}</span>
<span dir="{{dir}}" style="font-size:18px;color:var(--mut)">{{t.kmh}} · {{t.limit}} {{limit}} · {{t.odometer}} {{odo}}</span>
</div>
<div style="display:flex;flex-direction:column;gap:12px">
<div style="flex:1;border-radius:20px;background:var(--card);border:1px solid var(--line);padding:16px 18px;display:flex;flex-direction:column;justify-content:space-between"><span style="font-size:14px;color:var(--mut)">{{t.heading}} · <span style="color:#E8C872">{{t.qibla}} {{qrel}}</span></span><span style="font-family:""" + N8 + """;font-size:40px;font-weight:700;line-height:1">{{hdg}}°</span><span style="font-size:14px;color:var(--mut)">{{hdgName}}</span></div>
<button class="btn" onClick="{{resetTrip}}" style="flex:1;border-radius:20px;background:var(--card);border:1px solid var(--line);padding:16px 18px;flex-direction:column;align-items:stretch;justify-content:space-between;color:var(--txt)"><span style="font-size:14px;color:var(--mut)">{{t.trip}} · {{t.reset}}</span><span style="font-family:""" + N8 + """;font-size:36px;font-weight:700;line-height:1">{{dist}}<span style="font-family:Tajawal;font-size:15px;color:var(--mut)"> {{t.km}} · {{dur}}</span></span><span style="font-size:14px;color:var(--mut)">{{t.altitude}} {{alt}} {{t.m}} {{gradeTxt}}</span></button>
</div>
</div>
<div style="height:72px;display:flex;gap:10px">
<div style="width:420px;flex-shrink:0;border-radius:16px;background:var(--card);border:1px solid var(--line);padding:4px 16px;box-sizing:border-box;display:flex;flex-direction:column;justify-content:center">""" + bright_widget('br8', N8).replace('font-size:15px">{{t.brightness}}', 'font-size:13px">{{t.brightness}}') + """</div>
""" + dock_buttons().replace('class="app"', 'class="app" style="flex-direction:row;border-radius:14px"').replace('width="26" height="26"', 'width="20" height="20"') + """
</div>
</div>"""

LAYOUTS = [
  ('Main', 'خيار 1 · مدار', 'family=Readex+Pro:wght@200;300;400;500;600&amp;family=Saira+Condensed:wght@300;500;600', ORBIT, N1, '#FF8A3D', 'charcoal', "'Readex Pro',sans-serif"),
  ('Cockpit', 'خيار 2 · كوكبت وخريطة', 'family=Readex+Pro:wght@200;300;400;500;600&amp;family=Rajdhani:wght@500;600;700', COCKPIT, N2, '#4FA8FF', 'navy', "'Readex Pro',sans-serif"),
  ('Oled', 'خيار 3 · هادئ', 'family=Tajawal:wght@300;400;500&amp;family=Outfit:wght@100;200;300;400&amp;family=Readex+Pro:wght@400;500', CALM, N3, '#E2C08D', 'graphite', "'Tajawal',sans-serif"),
  ('Classic', 'خيار 5 · كلاسيك', 'family=Noto+Kufi+Arabic:wght@400;500;600&amp;family=Barlow+Condensed:wght@400;500;600&amp;family=Readex+Pro:wght@400;500', CLASSIC, N5, '#F5C542', 'navy', "'Noto Kufi Arabic',sans-serif"),
  ('Hud', 'خيار 6 · HUD', 'family=IBM+Plex+Sans+Arabic:wght@400;500&amp;family=Rajdhani:wght@500;600;700&amp;family=Readex+Pro:wght@400;500', HUD, N6, '#3FD0E0', 'black', "'IBM Plex Sans Arabic',sans-serif"),
  ('Widgets', 'خيار 7 · بطاقات', 'family=Readex+Pro:wght@300;400;500;600', WIDGETS, N7, '#4FA8FF', 'light', "'Readex Pro',sans-serif"),
  ('Rally', 'خيار 8 · رالي', 'family=Tajawal:wght@400;500;700&amp;family=Orbitron:wght@500;600;700;800&amp;family=Readex+Pro:wght@400;500', RALLY, N8, '#FF4D5E', 'charcoal', "'Tajawal',sans-serif"),
  ('Split', 'خيار 4 · تقسيم الشاشة', 'family=IBM+Plex+Sans+Arabic:wght@300;400;500;600&amp;family=Saira+Condensed:wght@400;500;600&amp;family=Readex+Pro:wght@400;500', SPLIT, N4, '#2FD9A0', 'charcoal', "'IBM Plex Sans Arabic',sans-serif"),
]

for name, title, fonts, screen, num, acc, bg, body_font in LAYOUTS:
    html = head(title, fonts) + frame(screen, num)
    html = html.replace('font-family:inherit', 'font-family:' + body_font)
    html = html.replace('__LOGIC__', LOGIC.replace('__ACC__', acc).replace('__BG__', bg).strip())
    (OUT / f'{name}.dc.html').write_text(html, encoding='utf-8')
    print(name, len(html))
