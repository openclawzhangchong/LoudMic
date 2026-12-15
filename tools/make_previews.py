# -*- coding: utf-8 -*-
"""
生成 docs/preview/ 下的界面预览 HTML。

这些 HTML 按 app/src/main/res/layout/activity_main.xml 的尺寸、间距与配色 1:1 复刻，
再由 tools/render_screenshots.sh 用 Edge 无头模式渲染成 PNG（docs/screenshots/、docs/banner.png）。

用法：python tools/make_previews.py
"""
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs", "preview")
os.makedirs(OUT, exist_ok=True)

BARS = 32

STATUS_ICONS = (
    '<span class="icons">'
    '<svg width="15" height="12" viewBox="0 0 15 12"><rect x="0" y="8" width="2.6" height="4" rx="1" fill="#F8FAFC"/>'
    '<rect x="3.8" y="5.6" width="2.6" height="6.4" rx="1" fill="#F8FAFC"/>'
    '<rect x="7.6" y="3" width="2.6" height="9" rx="1" fill="#F8FAFC"/>'
    '<rect x="11.4" y="0.4" width="2.6" height="11.6" rx="1" fill="#F8FAFC"/></svg>'
    '<svg width="16" height="12" viewBox="0 0 16 12" fill="none" stroke="#F8FAFC" stroke-width="1.6" stroke-linecap="round">'
    '<path d="M1.6 4.1a9.2 9.2 0 0 1 12.8 0"/><path d="M4.1 6.7a5.8 5.8 0 0 1 7.8 0"/>'
    '<circle cx="8" cy="10" r="1.15" fill="#F8FAFC" stroke="none"/></svg>'
    '<svg width="25" height="12" viewBox="0 0 25 12"><rect x="0.7" y="0.7" width="20" height="10.6" rx="3" fill="none" stroke="#F8FAFC" stroke-opacity=".55" stroke-width="1.2"/>'
    '<rect x="2.6" y="2.6" width="14" height="6.8" rx="1.6" fill="#F8FAFC"/>'
    '<rect x="22.4" y="3.9" width="2" height="4.2" rx="1" fill="#F8FAFC" fill-opacity=".55"/></svg>'
    '</span>'
)

SCREEN_CSS = """
*{box-sizing:border-box;margin:0;padding:0}
body{font-family:"Microsoft YaHei","Segoe UI",Roboto,"Noto Sans SC",sans-serif;color:#F8FAFC;-webkit-font-smoothing:antialiased}
.screenroot{position:relative;width:390px;height:844px;overflow:hidden;background:linear-gradient(180deg,#0B1220 0%,#0D1826 55%,#101F31 100%)}
.statusbar{position:absolute;left:0;right:0;top:0;height:34px;display:flex;align-items:center;justify-content:space-between;padding:0 20px 0 26px}
.statusbar .time{font-family:"Segoe UI",sans-serif;font-size:14px;font-weight:600;letter-spacing:.01em}
.statusbar .icons{display:flex;align-items:center;gap:7px}
.screen{padding:64px 22px 0}
.title{font-size:28px;font-weight:600;line-height:38px;letter-spacing:.01em}
.subtitle{margin-top:6px;font-size:14px;line-height:20px;color:#8CA3C0}
.card{background:#14202F;border:1px solid #223449;border-radius:20px;padding:18px}
.devrow{display:flex;align-items:center;gap:8px;height:16px}
.dot{width:10px;height:10px;border-radius:50%;display:block;flex:none}
.dot.on{background:#22D3A6}
.dot.off{background:#F59E0B}
.devlabel{font-size:12px;line-height:16px;letter-spacing:.08em;color:#8CA3C0}
.devname{margin-top:10px;font-size:21px;font-weight:600;line-height:29px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.devhint{margin-top:5px;font-size:13px;line-height:20px;color:#8CA3C0}
.meter{margin-top:16px;display:flex;gap:3px;height:52px}
.meter i{flex:1;border-radius:4px;display:block}
.row{display:flex;align-items:center;justify-content:space-between;height:21px}
.gain-label{font-size:15px;color:#E2E8F0}
.gain-val{font-size:15px;font-weight:600;color:#22D3A6}
.seek{position:relative;height:30px;margin-top:8px}
.seek .track{position:absolute;left:8px;right:8px;top:13px;height:4px;border-radius:2px;background:#243247}
.seek .fill{position:absolute;left:8px;top:13px;height:4px;border-radius:2px;background:#22D3A6}
.seek .thumb{position:absolute;top:7px;width:16px;height:16px;border-radius:50%;background:#22D3A6;box-shadow:0 1px 4px rgba(0,0,0,.45)}
.caption{font-size:12px;line-height:17px;color:#8CA3C0}
.switch-card{display:flex;align-items:center;justify-content:space-between}
.sw-title{font-size:15px;line-height:20px;color:#E2E8F0}
.sw-sub{margin-top:3px;font-size:12px;line-height:17px;color:#8CA3C0}
.switch{position:relative;width:46px;height:26px;border-radius:13px;flex:none;margin-left:8px}
.switch.on{background:rgba(34,211,166,.33)}
.switch.off{background:#334155}
.switch .knob{position:absolute;top:3px;width:20px;height:20px;border-radius:50%;background:#7C8DA6}
.switch.on .knob{left:23px;background:#22D3A6}
.switch.off .knob{left:3px}
.switch.disabled{opacity:.45}
.btn{margin-top:24px;height:68px;border-radius:24px;display:flex;align-items:center;justify-content:center;font-size:20px;font-weight:600;letter-spacing:.05em;color:#FFFFFF}
.btn.start{background:linear-gradient(90deg,#10B981,#0D9488);box-shadow:0 8px 22px rgba(13,148,136,.28)}
.btn.stop{background:linear-gradient(90deg,#EF4444,#DC2626);box-shadow:0 8px 22px rgba(220,38,38,.26)}
.status{margin-top:16px;text-align:center;font-size:14px;line-height:21px}
.status.muted{color:#8CA3C0}
.status.teal{color:#22D3A6}
.status.err{color:#F87171}
.tip{margin-top:12px;text-align:center;font-size:12px;line-height:22px;color:#6F86A3}
.home{position:absolute;left:50%;bottom:9px;width:124px;height:4px;border-radius:2px;background:rgba(248,250,252,.38);transform:translateX(-50%)}
"""

STANDALONE_CSS = "html,body{width:390px;height:844px;overflow:hidden;background:#0B1220}\n"


def meter_html(lit):
    parts = []
    for i in range(BARS):
        if i < lit:
            f = i / float(BARS - 1)
            c = "#22D3A6" if f < 0.65 else ("#FBBF24" if f < 0.86 else "#F87171")
        else:
            c = "#1C2A3E"
        parts.append('<i style="background:%s"></i>' % c)
    return "".join(parts)


def screen_body(dev_on, dev_name, hint, lit, gain_frac, gain_text,
                switch_on=True, switch_disabled=False, running=False,
                status_text="未开始", status_cls="muted"):
    switch_cls = ("on" if switch_on else "off") + (" disabled" if switch_disabled else "")
    btn_cls = "stop" if running else "start"
    btn_text = "停止扩音" if running else "开始扩音"
    fill_w = 294.0 * gain_frac          # 卡片内容宽 310 - 两端各 8
    return (
        '<div class="screenroot">'
        '<div class="statusbar"><span class="time">12:04</span>' + STATUS_ICONS + '</div>'
        '<div class="screen">'
        '<div class="title">随身麦克风</div>'
        '<div class="subtitle">手机说话 · 蓝牙音箱放音</div>'

        '<div class="card" style="margin-top:24px">'
        '<div class="devrow"><span class="dot %s"></span><span class="devlabel">输出设备</span></div>'
        '<div class="devname">%s</div>'
        '<div class="devhint">%s</div>'
        '<div class="meter">%s</div>'
        '</div>'

        '<div class="card" style="margin-top:14px">'
        '<div class="row"><span class="gain-label">麦克风增益</span><span class="gain-val">%s</span></div>'
        '<div class="seek"><span class="track"></span><span class="fill" style="width:%.1fpx"></span>'
        '<span class="thumb" style="left:%.1fpx"></span></div>'
        '<div class="caption">放大说话音量，过高会失真</div>'
        '</div>'

        '<div class="card switch-card" style="margin-top:14px">'
        '<div><div class="sw-title">优先使用蓝牙音箱</div><div class="sw-sub">关闭后强制用手机扬声器输出</div></div>'
        '<div class="switch %s"><span class="knob"></span></div>'
        '</div>'

        '<div class="btn %s">%s</div>'
        '<div class="status %s">%s</div>'
        '<div class="tip">小提示<br>蓝牙音箱走媒体传输，声音会有约 0.2～0.5 秒延迟。<br>把手机靠近嘴边、音箱朝向听众，可减少回声和啸叫。</div>'
        '</div>'
        '<div class="home"></div>'
        '</div>'
    ) % ("on" if dev_on else "off", dev_name, hint, meter_html(lit),
         gain_text, fill_w, fill_w, switch_cls, btn_cls, btn_text, status_cls, status_text)


STATES = {
    "01-connected-stopped": dict(
        dev_on=True, dev_name="Bose SoundLink Mini II",
        hint="已连接 · 开始后声音将从这里播放",
        lit=0, gain_frac=0.0, gain_text="1.0×",
        running=False, status_text="未开始", status_cls="muted",
    ),
    "02-running": dict(
        dev_on=True, dev_name="Bose SoundLink Mini II",
        hint="已连接 · 开始后声音将从这里播放",
        lit=26, gain_frac=100.0 / 300.0, gain_text="2.0×",
        switch_disabled=True, running=True,
        status_text="正在扩音 · 48 kHz · 输出至 Bose SoundLink Mini II", status_cls="teal",
    ),
    "03-no-bluetooth": dict(
        dev_on=False, dev_name="未发现蓝牙音箱",
        hint="请先在系统设置中连接蓝牙音箱；未连接时将从手机扬声器输出",
        lit=0, gain_frac=0.0, gain_text="1.0×",
        running=False, status_text="未开始", status_cls="muted",
    ),
}


def page(title, body, extra_css=""):
    return (
        '<!DOCTYPE html>\n<html lang="zh-CN"><head><meta charset="utf-8"><title>%s</title>'
        '<style>%s%s</style></head><body>%s</body></html>\n'
        % (title, SCREEN_CSS, extra_css, body)
    )


# ---------------- README 头图（1280x560） ----------------

MIC_SVG = (
    '<svg width="46" height="46" viewBox="0 0 24 24"><path fill="#22D3A6" '
    'd="M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3z'
    'M17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11L5,11c0,3.41 2.72,6.23 6,6.72L11,21h2v-3.28'
    'c3.28,-0.48 6,-3.3 6,-6.72h-1.7z"/></svg>'
)

BANNER_CSS = """
html,body{width:1280px;height:560px;overflow:hidden;background:#08101C}
.banner{position:relative;width:1280px;height:560px;overflow:hidden;background:linear-gradient(135deg,#07101B 0%,#0C1A2B 52%,#0E2434 100%);color:#F8FAFC}
.glow{position:absolute;border-radius:50%}
.g1{width:820px;height:820px;right:-200px;top:-260px;background:radial-gradient(circle,rgba(34,211,166,.22) 0%,rgba(34,211,166,0) 62%)}
.g2{width:660px;height:660px;left:-240px;bottom:-340px;background:radial-gradient(circle,rgba(59,130,246,.17) 0%,rgba(59,130,246,0) 62%)}
.left{position:absolute;left:78px;top:64px;width:700px}
.brand{display:flex;align-items:center;gap:20px}
.appicon{width:84px;height:84px;border-radius:24px;background:linear-gradient(160deg,#13263C,#0E1B2C);border:1px solid #24405A;display:flex;align-items:center;justify-content:center;box-shadow:0 12px 30px rgba(0,0,0,.35)}
.b-title{font-size:44px;font-weight:600;line-height:50px;letter-spacing:.02em}
.b-en{margin-top:4px;font-size:14px;letter-spacing:.24em;color:#22D3A6;font-family:"Segoe UI",sans-serif;font-weight:600}
.b-tagline{margin-top:46px;font-size:35px;font-weight:600;line-height:54px;color:#E8F1FA;letter-spacing:.01em}
.chips{margin-top:40px;display:flex;flex-wrap:wrap;gap:12px}
.chip{padding:9px 16px;border-radius:999px;background:rgba(34,211,166,.10);border:1px solid rgba(34,211,166,.34);color:#9DEBD9;font-size:15px;line-height:20px}
.phone{position:absolute;right:112px;top:35px;width:234px;height:490px;border-radius:40px;background:#0B1220;border:8px solid #0B1220;box-shadow:0 0 0 1px #2B3E56,0 34px 90px rgba(0,0,0,.6);overflow:hidden}
.phone .screenroot{width:390px;height:844px;transform:scale(.56);transform-origin:top left}
"""


def build_banner():
    phone_screen = screen_body(**STATES["02-running"])
    body = (
        '<div class="banner">'
        '<div class="glow g1"></div><div class="glow g2"></div>'
        '<div class="left">'
        '<div class="brand"><div class="appicon">' + MIC_SVG + '</div>'
        '<div><div class="b-title">随身麦克风</div><div class="b-en">LOUDMIC · ANDROID</div></div></div>'
        '<div class="b-tagline">把手机变成蓝牙音箱的<br>无线麦克风</div>'
        '<div class="chips"><span class="chip">实时扩音</span><span class="chip">蓝牙 A2DP 输出</span>'
        '<span class="chip">20 ms 低延迟分块</span><span class="chip">Android 8.0+</span></div>'
        '</div>'
        '<div class="phone">' + phone_screen + '</div>'
        '</div>'
    )
    return page("LoudMic banner", body, BANNER_CSS)


def main():
    for name, state in STATES.items():
        html = page(name, screen_body(**state), STANDALONE_CSS)
        with open(os.path.join(OUT, name + ".html"), "w", encoding="utf-8", newline="\n") as f:
            f.write(html)
        print("wrote", name + ".html")
    with open(os.path.join(OUT, "banner.html"), "w", encoding="utf-8", newline="\n") as f:
        f.write(build_banner())
    print("wrote banner.html")


if __name__ == "__main__":
    main()
