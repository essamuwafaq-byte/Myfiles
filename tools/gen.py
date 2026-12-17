import cairosvg, os, sys
R = sys.argv[1]
res = os.path.join(R, "app/src/main/res")
os.makedirs(res + "/drawable-nodpi", exist_ok=True); os.makedirs(res + "/xml", exist_ok=True); os.makedirs(R + "/app/src/main/assets", exist_ok=True)
C = {"coral":("#FF6F61","#3A0E09"),"amber":("#FFB347","#3A2200"),"yellow":("#FFE08A","#3A2A00"),"rasp":("#C2255C","#FFFFFF"),"pink":("#FF8FA3","#4A1020"),"orange":("#FF9F43","#2A1000"),"peach":("#FFD6A5","#4A2A00"),"wine":("#7A1E3C","#FFFFFF")}
G = {
"youtube":"M3 7a3 3 0 0 1 3-3h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3zM10 9l5 3-5 3z",
"instagram":"M7 3h10a4 4 0 0 1 4 4v10a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V7a4 4 0 0 1 4-4zM12 8.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7zM17.2 6.8h.01",
"facebook":"M15 3h-2.5A3.5 3.5 0 0 0 9 6.5V10H6.5v3.5H9V21h3.5v-7.5H15l.5-3.5h-3V7a1 1 0 0 1 1-1H15z",
"whatsapp":"M4 20l1.3-4A8 8 0 1 1 8 18.7zM9 9.5c0 3 2.5 5.5 5.5 5.5",
"chatgpt":"M12 2.8l7.8 4.5v9.4L12 21.2l-7.8-4.5V7.3zM12 7v10M7.7 9.5l8.6 5M16.3 9.5l-8.6 5",
"photos":"M12 12V4a4 4 0 0 1 0 8zM12 12h8a4 4 0 0 1-8 0zM12 12v8a4 4 0 0 1 0-8zM12 12H4a4 4 0 0 1 8 0z",
"gmail":"M3 6h18v12H3zM3 7l9 6 9-6",
"maps":"M12 21s-6.5-5.8-6.5-11a6.5 6.5 0 0 1 13 0c0 5.2-6.5 11-6.5 11zM12 7.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z",
"chrome":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM12 9h8.5M9.4 13.5L5.2 6.2M14.6 13.5l-4.2 7.3",
"brave":"M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6zM9 10.5h.01M15 10.5h.01M10 14.5l2 1.5 2-1.5",
"phone":"M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2",
"messages":"M4 5h16v11H9l-5 4zM8 9h8M8 12.5h5",
"camera":"M4 8h3l2-3h6l2 3h3v11H4zM12 10a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7z",
"settings":"M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM12 2v3M12 19v3M4.2 4.2l2.1 2.1M17.7 17.7l2.1 2.1M2 12h3M19 12h3M4.2 19.8l2.1-2.1M17.7 6.3l2.1-2.1",
"claude":"M12 3v18M3 12h18M5.6 5.6l12.8 12.8M18.4 5.6L5.6 18.4",
"playstore":"M6 3.5l13 8.5-13 8.5zM6 3.5l8 8.5-8 8.5",
"calendar":"M4 6h16v14H4zM4 10h16M8 3v5M16 3v5",
"spotify":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM7.5 9.5c3-1 6.5-.8 9.5.8M8 13c2.5-.7 5.2-.5 7.5.8M8.5 16c2-.5 4-.3 5.8.6",
"google":"M20 12a8 8 0 1 1-2.3-5.6M20 12h-8",
"playstation":"M6 12h4M8 10v4M15 11h.01M18 13h.01M7 6h10a4 4 0 0 1 4 4v4a4 4 0 0 1-7 2.6h-4A4 4 0 0 1 3 14v-4a4 4 0 0 1 4-4z",
"telegram":"M21 4L3 11l6 2 2 6 3-4 5 4zM9 13l9-7",
"contacts":"M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM4 21c1-4 4.5-6 8-6s7 2 8 6",
"clock":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2",
"files":"M3 6a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
"calculator":"M6 3h12v18H6zM9 7h6M9 12h.01M12 12h.01M15 12h.01M9 15.5h.01M12 15.5h.01M15 15.5h.01M9 19h.01M12 19h.01",
"gallery":"M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4M15.5 9.5h.01",
"gemini":"M12 3c.8 4.8 4.2 8.2 9 9-4.8.8-8.2 4.2-9 9-.8-4.8-4.2-8.2-9-9 4.8-.8 8.2-4.2 9-9z",
"x":"M5 4l14 16M19 4L5 20",
"discord":"M7 7c3-1.3 7-1.3 10 0l2 9c-1.5 1.3-3 2-4.5 2.3L13.5 16h-3l-1 2.3C8 18 6.5 17.3 5 16zM9.5 12h.01M14.5 12h.01",
"messenger":"M12 3a9 8.5 0 0 0-4.5 15.8V21l2.6-1.5A9 8.5 0 1 0 12 3zM7.5 13.5l3-3.2 2.2 2 3.8-2.8-3 3.3-2.2-2z",
"waze":"M5 15a7 7 0 1 1 14-2c0 3-2.5 5-5.5 5h-4M9 10.5h.01M14 10.5h.01M9.5 13.5c1.5 1 3.5 1 5 0M7 20a1.5 1.5 0 1 0 0-.1M15 20a1.5 1.5 0 1 0 0-.1",
"ytmusic":"M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10zM11 10l3 2-3 2z",
"reddit":"M12 9c-4 0-7 2-7 5s3 5 7 5 7-2 7-5-3-5-7-5zM12 9l1-5 4 1M17.5 5a1 1 0 1 0 0 .1M9.5 13h.01M14.5 13h.01M9.5 16c1.5.8 3.5.8 5 0",
"weather":"M7 18a4 4 0 0 1-.5-8A5.5 5.5 0 0 1 17 9a4.5 4.5 0 0 1 0 9z",
}
COL = {"youtube":"coral","instagram":"amber","facebook":"yellow","whatsapp":"rasp","chatgpt":"pink","photos":"peach","gmail":"wine","maps":"orange","chrome":"yellow","brave":"orange","phone":"amber","messages":"pink","camera":"coral","settings":"wine","claude":"rasp","playstore":"peach","calendar":"coral","spotify":"rasp","google":"amber","playstation":"wine","telegram":"orange","contacts":"yellow","clock":"peach","files":"amber","calculator":"pink","gallery":"yellow","gemini":"peach","x":"amber","discord":"pink","messenger":"orange","waze":"yellow","ytmusic":"coral","reddit":"orange","weather":"amber"}
def svg(bg, ink, path):
    s = 512/24*0.52; off = 256 - 12*s
    p = f'<path d="{path}" fill="none" stroke="{ink}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>' if path else ""
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512"><rect width="512" height="512" rx="128" fill="{bg}"/><g transform="translate({off},{off}) scale({s})">{p}</g></svg>'
for n, path in G.items():
    bg, ink = C[COL[n]]
    cairosvg.svg2png(bytestring=svg(bg, ink, path).encode(), write_to=f"{res}/drawable-nodpi/{n}.png", output_width=192, output_height=192)
for i, k in enumerate(["coral","amber","yellow","rasp","pink","orange","peach","wine"]):
    bg, _ = C[k]
    cairosvg.svg2png(bytestring=f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512"><rect width="512" height="512" rx="128" fill="{bg}"/></svg>'.encode(), write_to=f"{res}/drawable-nodpi/iconback{i+1}.png", output_width=192, output_height=192)
cairosvg.svg2png(bytestring=b'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512"><rect width="512" height="512" rx="128" fill="#FFFFFF"/></svg>', write_to=f"{res}/drawable-nodpi/iconmask.png", output_width=192, output_height=192)
M = [
("youtube","com.google.android.youtube/com.google.android.youtube.app.honeycomb.Shell$HomeActivity"),
("whatsapp","com.whatsapp/com.whatsapp.Main"),
("whatsapp","com.whatsapp.w4b/com.whatsapp.Main"),
("instagram","com.instagram.android/com.instagram.mainactivity.LauncherActivity"),
("instagram","com.instagram.android/com.instagram.android.activity.MainTabActivity"),
("facebook","com.facebook.katana/com.facebook.katana.LoginActivity"),
("chatgpt","com.openai.chatgpt/com.openai.chatgpt.MainActivity"),
("photos","com.google.android.apps.photos/com.google.android.apps.photos.home.HomeActivity"),
("gmail","com.google.android.gm/com.google.android.gm.ConversationListActivityGmail"),
("maps","com.google.android.apps.maps/com.google.android.maps.MapsActivity"),
("chrome","com.android.chrome/com.google.android.apps.chrome.Main"),
("brave","com.brave.browser/com.google.android.apps.chrome.Main"),
("phone","com.google.android.dialer/com.google.android.dialer.extensions.GoogleDialtactsActivity"),
("phone","com.android.contacts/com.android.contacts.DialtactsActivity"),
("phone","com.oneplus.dialer/com.oneplus.dialer.DialtactsActivity"),
("phone","com.android.contacts/com.android.contacts.DialtactsActivityAlias"),
("messages","com.google.android.apps.messaging/com.google.android.apps.messaging.ui.ConversationListActivity"),
("camera","com.oplus.camera/com.oplus.camera.Camera"),
("camera","com.oneplus.camera/com.oneplus.camera.OPCameraActivity"),
("settings","com.android.settings/com.android.settings.Settings"),
("claude","com.anthropic.claude/com.anthropic.claude.mainactivity.MainActivity"),
("playstore","com.android.vending/com.android.vending.AssetBrowserActivity"),
("calendar","com.google.android.calendar/com.android.calendar.AllInOneActivity"),
("spotify","com.spotify.music/com.spotify.music.MainActivity"),
("google","com.google.android.googlequicksearchbox/com.google.android.googlequicksearchbox.SearchActivity"),
("playstation","com.scee.psxandroid/com.scee.psxandroid.activity.TopActivity"),
("telegram","org.telegram.messenger/org.telegram.ui.LaunchActivity"),
("telegram","org.telegram.messenger/org.telegram.messenger.DefaultIcon"),
("contacts","com.google.android.contacts/com.android.contacts.activities.PeopleActivity"),
("contacts","com.android.contacts/com.android.contacts.activities.PeopleActivity"),
("clock","com.google.android.deskclock/com.android.deskclock.DeskClock"),
("clock","com.coloros.alarmclock/com.oplus.alarmclock.AlarmClock"),
("files","com.google.android.apps.nbu.files/com.google.android.apps.nbu.files.home.HomeActivity"),
("files","com.coloros.filemanager/com.oplus.filemanager.main.ui.MainActivity"),
("calculator","com.google.android.calculator/com.android.calculator2.Calculator"),
("calculator","com.coloros.calculator/com.android.calculator2.Calculator"),
("gallery","com.coloros.gallery3d/com.oplus.gallery.framework.app.GalleryActivity"),
("gallery","com.oneplus.gallery/com.oneplus.gallery.OPGalleryActivity"),
("youtube","com.google.android.youtube/com.google.android.apps.youtube.app.watchwhile.WatchWhileActivity"),
("youtube","com.google.android.youtube/com.google.android.apps.youtube.app.watchwhile.MainActivity"),
("youtube","com.google.android.youtube/com.google.android.youtube.HomeActivity"),
("phone","com.android.contacts/com.android.dialer.DialtactsActivity"),
("phone","com.android.contacts/com.oplus.dialer.OplusDialtactsActivity"),
("phone","com.android.dialer/com.android.dialer.main.impl.MainActivity"),
("phone","com.android.dialer/com.android.dialer.DialtactsActivity"),
("phone","com.google.android.dialer/com.android.dialer.main.impl.MainActivity"),
("gemini","com.google.android.apps.bard/com.google.android.apps.bard.shellapp.BardEntryPointActivity"),
("x","com.twitter.android/com.twitter.android.StartActivity"),
("discord","com.discord/com.discord.main.MainActivity"),
("discord","com.discord/com.discord.app.AppActivity$Main"),
("messenger","com.facebook.orca/com.facebook.orca.auth.StartScreenActivity"),
("waze","com.waze/com.waze.FreeMapAppActivity"),
("ytmusic","com.google.android.apps.youtube.music/com.google.android.apps.youtube.music.activities.MusicActivity"),
("reddit","com.reddit.frontpage/launcher.default"),
("clock","com.coloros.alarmclock/com.coloros.alarmclock.AlarmClock"),
("clock","com.oneplus.deskclock/com.oneplus.deskclock.DeskClock"),
("calculator","com.oneplus.calculator/com.oneplus.calculator.Calculator"),
("calculator","com.coloros.calculator/com.coloros.calculator.Calculator"),
("weather","com.coloros.weather2/com.oplus.weather.main.view.WeatherMainActivity"),
("weather","com.oneplus.weather/com.oneplus.weather.app.MainActivity"),
("weather","com.coloros.weather2/com.coloros.weather.main.view.WeatherMainActivity"),
]
xml = ['<?xml version="1.0" encoding="utf-8"?>', '<resources>',
 '  <iconback img1="iconback1" img2="iconback2" img3="iconback3" img4="iconback4" img5="iconback5" img6="iconback6" img7="iconback7" img8="iconback8" />',
 '  <scale factor="0.72" />']
for d, c in M:
    xml.append(f'  <item component="ComponentInfo{{{c}}}" drawable="{d}" />')
xml.append('</resources>')
x = "\n".join(xml) + "\n"
open(f"{res}/xml/appfilter.xml","w").write(x); open(R + "/app/src/main/assets/appfilter.xml","w").write(x)
dr = ['<?xml version="1.0" encoding="utf-8"?>','<resources>','  <version>1</version>','  <category title="Sunset" />'] + [f'  <item drawable="{n}" />' for n in G] + ['</resources>']
open(f"{res}/xml/drawable.xml","w").write("\n".join(dr)+"\n")
print(len(G), "icons,", len(M), "app links")
