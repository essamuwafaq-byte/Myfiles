# Builds the Outline Icons pack (formerly Glass / Red / Space / Ocean / Sunset Icons) from tools/apps.txt (the list copied by the app's "Copy my app list" button).
import cairosvg, os, re, sys, hashlib
R, THEME = sys.argv[1], sys.argv[2]  # theme: wine or forest
SRC = os.path.join(R, "app/src", THEME)
res = SRC + "/res"
os.makedirs(res + "/drawable-nodpi", exist_ok=True); os.makedirs(res + "/xml", exist_ok=True); os.makedirs(SRC + "/assets", exist_ok=True)
C = {"line":(None,"#FFF1DC"), "gold":("#FFC465","#4A1426")} if THEME == "wine" else {"leaf":("#17351F","#FFB773"), "gold":("#FFB773","#17351F")}
# These sit in the dock, so they are filled gold. Everything else is outlined.
DOCK = {"com.truecaller","com.whatsapp","com.brave.browser","app.morphe.android.youtube"}
ORDER = list(C)
G = {
"youtube":"M3 7a3 3 0 0 1 3-3h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3zM10 9l5 3-5 3z",
"instagram":"M7 3h10a4 4 0 0 1 4 4v10a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V7a4 4 0 0 1 4-4zM12 8.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7zM17.2 6.8h.01",
"facebook":"M15 3h-2.5A3.5 3.5 0 0 0 9 6.5V10H6.5v3.5H9V21h3.5v-7.5H15l.5-3.5h-3V7a1 1 0 0 1 1-1H15z",
"whatsapp":"M4 20l1.3-4A8 8 0 1 1 8 18.7zM9 9.5c0 3 2.5 5.5 5.5 5.5",
"chatgpt":"M12 2.8l7.8 4.5v9.4L12 21.2l-7.8-4.5V7.3zM12 7v10M7.7 9.5l8.6 5M16.3 9.5l-8.6 5",
"photos":"M12 12V4a4 4 0 0 1 0 8zM12 12h8a4 4 0 0 1-8 0zM12 12v8a4 4 0 0 1 0-8zM12 12H4a4 4 0 0 1 8 0z",
"mail":"M3 6h18v12H3zM3 7l9 6 9-6",
"pin":"M12 21s-6.5-5.8-6.5-11a6.5 6.5 0 0 1 13 0c0 5.2-6.5 11-6.5 11zM12 7.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z",
"chrome":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM12 9h8.5M9.4 13.5L5.2 6.2M14.6 13.5l-4.2 7.3",
"brave":"M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6zM9 10.5h.01M15 10.5h.01M10 14.5l2 1.5 2-1.5",
"phone":"M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2",
"chat":"M4 5h16v11H9l-5 4zM8 9h8M8 12.5h5",
"camera":"M4 8h3l2-3h6l2 3h3v11H4zM12 10a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7z",
"settings":"M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM12 2v3M12 19v3M4.2 4.2l2.1 2.1M17.7 17.7l2.1 2.1M2 12h3M19 12h3M4.2 19.8l2.1-2.1M17.7 6.3l2.1-2.1",
"claude":"M12 3v18M3 12h18M5.6 5.6l12.8 12.8M18.4 5.6L5.6 18.4",
"playstore":"M6 3.5l13 8.5-13 8.5zM6 3.5l8 8.5-8 8.5",
"calendar":"M4 6h16v14H4zM4 10h16M8 3v5M16 3v5",
"google":"M20 12a8 8 0 1 1-2.3-5.6M20 12h-8",
"gamepad":"M6 12h4M8 10v4M15 11h.01M18 13h.01M7 6h10a4 4 0 0 1 4 4v4a4 4 0 0 1-7 2.6h-4A4 4 0 0 1 3 14v-4a4 4 0 0 1 4-4z",
"telegram":"M21 4L3 11l6 2 2 6 3-4 5 4zM9 13l9-7",
"person":"M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM4 21c1-4 4.5-6 8-6s7 2 8 6",
"clock":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2",
"folder":"M3 6a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
"calculator":"M6 3h12v18H6zM9 7h6M9 12h.01M12 12h.01M15 12h.01M9 15.5h.01M12 15.5h.01M15 15.5h.01M9 19h.01M12 19h.01",
"image":"M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4M15.5 9.5h.01",
"sparkle":"M12 3c.8 4.8 4.2 8.2 9 9-4.8.8-8.2 4.2-9 9-.8-4.8-4.2-8.2-9-9 4.8-.8 8.2-4.2 9-9z",
"x":"M5 4l14 16M19 4L5 20",
"discord":"M7 7c3-1.3 7-1.3 10 0l2 9c-1.5 1.3-3 2-4.5 2.3L13.5 16h-3l-1 2.3C8 18 6.5 17.3 5 16zM9.5 12h.01M14.5 12h.01",
"messenger":"M12 3a9 8.5 0 0 0-4.5 15.8V21l2.6-1.5A9 8.5 0 1 0 12 3zM7.5 13.5l3-3.2 2.2 2 3.8-2.8-3 3.3-2.2-2z",
"waze":"M5 15a7 7 0 1 1 14-2c0 3-2.5 5-5.5 5h-4M9 10.5h.01M14 10.5h.01M9.5 13.5c1.5 1 3.5 1 5 0M7 20a1.5 1.5 0 1 0 0-.1M15 20a1.5 1.5 0 1 0 0-.1",
"music":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10zM11 10l3 2-3 2z",
"reddit":"M12 9c-4 0-7 2-7 5s3 5 7 5 7-2 7-5-3-5-7-5zM12 9l1-5 4 1M17.5 5a1 1 0 1 0 0 .1M9.5 13h.01M14.5 13h.01M9.5 16c1.5.8 3.5.8 5 0",
"cloud":"M7 18a4 4 0 0 1-.5-8A5.5 5.5 0 0 1 17 9a4.5 4.5 0 0 1 0 9z",
"tv":"M3 6h18v11H3zM8 21h8M12 17v4",
"bag":"M5 8h14l-1 12H6zM9 8V6a3 3 0 0 1 6 0v2",
"card":"M3 6h18v12H3zM3 10h18M7 15h4",
"dollar":"M12 3v18M16 7.5c-.8-1.5-2.3-2-4-2-2.2 0-4 1.2-4 3s1.8 2.6 4 3.2 4 1.4 4 3.3-1.8 3-4 3c-1.8 0-3.4-.7-4.2-2.2",
"plane":"M10.5 21l1.5-6-6 2-1.5-1.5L10 12 5 6.5 6.5 5l7 4 4-4a2 2 0 0 1 3 3l-4 4 4 7-1.5 1.5L13.5 15l-2 6z",
"globe":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18",
"download":"M12 4v11M7 10l5 5 5-5M5 20h14",
"doc":"M6 3h8l4 4v14H6zM14 3v4h4M9 12h6M9 16h6",
"sheet":"M4 4h16v16H4zM4 10h16M4 15h16M10 4v16",
"slides":"M3 5h18v11H3zM12 16v4M8 20h8",
"shield":"M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6zM9 12l2 2 4-4",
"home":"M3 11l9-7 9 7v9H3zM9 20v-6h6v6",
"video":"M3 7h12v10H3zM15 10l6-3v10l-6-3",
"mic":"M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5 11a7 7 0 0 0 14 0M12 18v3",
"note":"M4 20h4L19 9l-4-4L4 16zM14 6l4 4",
"compass":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM15.5 8.5l-2 5-5 2 2-5z",
"gauge":"M4 17a8 8 0 1 1 16 0M12 17l4-5",
"palette":"M12 3a9 9 0 1 0 0 18c1.5 0 2-1 2-2s-1-1.5-1-2.5 1-1.5 2-1.5h2a4 4 0 0 0 4-4c0-4.4-4-8-9-8zM7.5 11h.01M10 7h.01M15 7h.01",
"moon":"M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z",
"food":"M7 3v8a2 2 0 0 0 4 0V3M9 11v10M17 3c-2 1-3 4-3 7h3v11",
"heart":"M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.6-7 10-7 10z",
"bolt":"M13 3L5 14h6l-1 7 8-11h-6z",
"wifi":"M4 9.5a12 12 0 0 1 16 0M7 13a7.5 7.5 0 0 1 10 0M10 16.5a3 3 0 0 1 4 0M12 20h.01",
"remote":"M8 3h8v18H8zM12 7h.01M10 11h4M10 14h4",
"chart":"M4 20V12M9.5 20V6M15 20v-9M20.5 20V3",
"cctv":"M4 8h12l4 3-4 3H4zM8 14v6M5 20h6",
"bed":"M3 7v12M3 15h18v4M21 15v-3a3 3 0 0 0-3-3h-7v6M7 12a1.5 1.5 0 1 0 0-.1",
"pill":"M5 12.5l7.5-7.5a3.9 3.9 0 0 1 5.5 5.5L10.5 18A3.9 3.9 0 0 1 5 12.5zM8.8 8.8l5.5 5.5",
"car":"M3 14l2-5a2 2 0 0 1 2-1.5h10a2 2 0 0 1 2 1.5l2 5v4H3zM3 14h18M7 18v2M17 18v2",
"twitch":"M5 3h15v11l-4 4h-4l-3 3v-3H5zM11 8v4M15 8v4",
"steam":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM15 7.5a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM5 14l5 2M13.5 11l-3 4",
"cone":"M9.5 4h5l4 14H5.5zM4 20h16M8 12h8",
"linkedin":"M4 9h3v11H4zM5.5 4.5a1 1 0 1 0 0 .1M10 9h3v2c1-1.5 2-2 3.5-2 2.5 0 3.5 1.5 3.5 4v7h-3v-6c0-1.5-.5-2.3-1.7-2.3S13 12.5 13 14v6h-3z",
"box":"M4 7l8-4 8 4v10l-8 4-8-4zM4 7l8 4 8-4M12 11v10",
"lens":"M4 8V5h3M17 5h3v3M20 16v3h-3M7 19H4v-3M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z",
"translate":"M4 5h9M8.5 3v2M6 5c0 4 3 7 6 8M11 5c0 3-3 7-7 8M13 20l4-9 4 9M14.5 17h5",
"dots":"M8 6h.01M12 6h.01M16 6h.01M8 10h.01M12 10h.01M16 10h.01M8 14h.01M12 14h.01M16 14h.01M12 18h.01",
"cpu":"M7 7h10v10H7zM10 3v4M14 3v4M10 17v4M14 17v4M3 10h4M3 14h4M17 10h4M17 14h4",
"upload":"M12 20V8M7 13l5-5 5 5M5 4h14",
"swap":"M7 4v16M4 7l3-3 3 3M17 20V4M14 17l3 3 3-3",
"scan":"M4 8V5h3M17 5h3v3M20 16v3h-3M7 19H4v-3M7 12h10",
"keyboard":"M3 6h18v12H3zM7 10h.01M11 10h.01M15 10h.01M7 14h10",
"tool":"M15 6a4 4 0 0 0 5 5l-9 9a2.1 2.1 0 0 1-3-3l9-9a4 4 0 0 1-2-2zM15 6l3-3",
}
# label keyword -> glyph, checked in order
RULES = [
("youtube","youtube"),("yt studio","video"),("yt music","music"),("instagram","instagram"),("facebook","facebook"),("whatsapp","whatsapp"),
("chatgpt","chatgpt"),("deepseek","chat"),("gemini","sparkle"),("claude","claude"),("mind pilot","sparkle"),("mind space","sparkle"),
("google tv","tv"),("google one","google"),("google","google"),("gmail","mail"),("maps","pin"),("find hub","pin"),("waze","waze"),
("chrome","chrome"),("brave","brave"),("internet","globe"),("truecaller","phone"),("phone manager","shield"),("phone","phone"),
("messages","chat"),("messenger","messenger"),("viber","phone"),("telegram","telegram"),("discord","discord"),("x","x"),("reddit","reddit"),
("twitch","twitch"),("linkedin","linkedin"),("camera","camera"),("osee","scan"),("lens","lens"),("photos","photos"),("lightroom","image"),
("canva","palette"),("theme store","palette"),("settings","settings"),("play store","playstore"),("calendar","calendar"),("contacts","person"),
("clock","clock"),("calculator","calculator"),("files","folder"),("documents","doc"),("docs","doc"),("word","doc"),("sheets","sheet"),
("excel","sheet"),("powerpoint","slides"),("drive","folder"),("notes","note"),("recorder","mic"),("weather","cloud"),("compass","compass"),
("speedtest","gauge"),("ps app","gamepad"),("steam","steam"),("g2a","gamepad"),("game assistant","gamepad"),("where winds meet","gamepad"),
("netflix","tv"),("tod","tv"),("tivimate","tv"),("iptv","tv"),("ott","tv"),("trex","tv"),("mtivi","tv"),("streamvault","tv"),("nuvio","tv"),
("cinemahome","tv"),("nyx","tv"),("ipvio","tv"),("iraqi cinema","video"),("videos","video"),("vlc","cone"),("car player","car"),
("xtream","car"),("headswap","car"),("aaenabler","car"),("send files to tv","upload"),("meet","video"),("translate","translate"),
("amazon","bag"),("best buy","bag"),("miswag","bag"),("defacto","bag"),("elryan","bag"),("ozoon","bag"),("jum3a","bag"),("orderii","bag"),
("mercato smart","card"),("mercato","bag"),("talabat","food"),("toters","food"),("wasil","food"),("baly","car"),
("wallet","card"),("zaincash","card"),("superqi","card"),("budgetit","dollar"),("pocket sense","dollar"),("tradingview","chart"),
("booking","bed"),("qatar","plane"),("flightradar","plane"),("proton","shield"),("safety","shield"),("samsung health","heart"),
("fitbit","dots"),("medscape","pill"),("bnf","pill"),("salatuk","moon"),("home","home"),("smarthome","home"),("xiaomi home","home"),
("tcl home","home"),("tosot","home"),("ezviz","cctv"),("ir remote","remote"),("alwatani","wifi"),("zain iraq","wifi"),("asiacell","wifi"),
("swiftkey","keyboard"),("rar","box"),("bittorrent","download"),("downloader","download"),("apkmirror","download"),("f-droid","box"),
("morphe","tool"),("microg","tool"),("os updater","upload"),("cpu-z","cpu"),("clone phone","swap"),("community","chat"),
("zen space","moon"),("merge pdf","doc"),("open launcher","home"),("sunset icons","sparkle"),("ocean icons","sparkle"),("space icons","sparkle"),("red icons","sparkle"),("glass icons","sparkle"),("outline icons","sparkle"),("forest icons","sparkle"),("365scores","chart"),("teami","gamepad"),
("gudea","shield"),("aynIQ".lower(),"shield"),("fluxer","bolt"),("orrin","sparkle"),
]
def glyph_for(label):
    l = label.lower()
    for k, g in RULES:
        if k == "x":
            if l == "x": return g
            continue
        if k in l: return g
    return None
def color_for(comp):
    return "gold" if comp.split("/")[0] in DOCK else ORDER[0]
def tile(bg):
    if THEME == "forest": return f'<circle cx="256" cy="256" r="248" fill="{bg}"/>'
    if bg: return f'<rect x="8" y="8" width="496" height="496" rx="158" fill="{bg}"/>'
    return '<rect x="18" y="18" width="476" height="476" rx="150" fill="none" stroke="#FFF1DC" stroke-width="20"/>'
def svg_glyph(bg, ink, path):
    s = 512/24*0.5; off = 256 - 12*s
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512">{tile(bg)}<g transform="translate({off},{off}) scale({s})"><path d="{path}" fill="none" stroke="{ink}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></g></svg>'
def svg_letter(bg, ink, txt):
    size = 250 if len(txt) == 1 else 200
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512">{tile(bg)}<text x="256" y="256" dy="0.35em" text-anchor="middle" font-family="Inter" font-weight="700" font-size="{size}" fill="{ink}">{txt}</text></svg>'
apps = []
for line in open(os.path.join(R, "tools/apps.txt"), encoding="utf-8"):
    if " = " not in line: continue
    label, comp = line.rstrip("\n").rsplit(" = ", 1)
    apps.append((label.strip(), comp.strip()))
items, made = [], {}
for label, comp in apps:
    g = glyph_for(label)
    col = color_for(comp)
    if g:
        key = f"g_{g}_{col}"
        if key not in made: made[key] = svg_glyph(*C[col], G[g])
    else:
        latin = re.sub(r"[^A-Za-z0-9]", "", label)
        txt = (latin[:1] or "?").upper()
        key = "l_" + (txt.lower() if txt.isalpha() else "n" + txt) + "_" + col
        if key not in made: made[key] = svg_letter(*C[col], txt)
    items.append((key, comp, label))
for key, svg in made.items():
    cairosvg.svg2png(bytestring=svg.encode(), write_to=f"{res}/drawable-nodpi/{key}.png", output_width=288, output_height=288)
xml = ['<?xml version="1.0" encoding="utf-8"?>', '<resources>']
for key, comp, label in items:
    xml.append(f'  <item component="ComponentInfo{{{comp}}}" drawable="{key}" />')
xml.append('</resources>')
x = "\n".join(xml) + "\n"
open(f"{res}/xml/appfilter.xml","w").write(x); open(SRC + "/assets/appfilter.xml","w").write(x)
dr = ['<?xml version="1.0" encoding="utf-8"?>','<resources>','  <version>1</version>','  <category title="Outline" />'] + [f'  <item drawable="{k}" />' for k in sorted(made)] + ['</resources>']
open(f"{res}/xml/drawable.xml","w").write("\n".join(dr)+"\n")
open(os.path.join(R, "tools/preview_list.txt"), "w").write("\n".join(f"{k}\t{l}" for k, c, l in items))
print(len(items), "apps,", len(made), "icon images,", sum(1 for k,_,_ in items if k.startswith("l_")), "letter icons")
