import os, sys
root = sys.argv[1]
res = os.path.join(root, "app/src/main/res")
dr = os.path.join(res, "drawable"); bdr = os.path.join(root, "app/src/master/res/drawable"); mm = os.path.join(res, "mipmap-anydpi-v26")
C = {
 "blue":   dict(light="#4F80E8", dark="#1B3A80", mid="#2F5BC0", tint="#DCE6FA", neon="#7FB0FF", deep="#1B3A80", lamp="#FFC83D"),
 "teal":   dict(light="#2CC2AD", dark="#0B5E55", mid="#13897A", tint="#D3F1EC", neon="#5FE3CF", deep="#0B5E55", lamp="#FFC83D"),
 "orange": dict(light="#FF9A52", dark="#C2410C", mid="#E2611F", tint="#FFE5D3", neon="#FFB37A", deep="#9A3412", lamp="#2D3452"),
 "purple": dict(light="#9B72F8", dark="#4C1D95", mid="#7240D8", tint="#EAE0FE", neon="#B79BFF", deep="#4C1D95", lamp="#FFC83D"),
}
def rr(x,y,w,h,r):
    return (f"M{x+r},{y}H{x+w-r}A{r},{r} 0 0 1 {x+w},{y+r}V{y+h-r}A{r},{r} 0 0 1 {x+w-r},{y+h}"
            f"H{x+r}A{r},{r} 0 0 1 {x},{y+h-r}V{y+r}A{r},{r} 0 0 1 {x+r},{y}Z")
def circ(cx,cy,r): return f"M{cx-r},{cy}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0Z"
HEAD = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- App icon choice (Settings → Appearance → App icon). Generated, see AppIcons.kt -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"{extra}\n'
        '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n')
def fill(d, c, alpha=None):
    a = f' android:fillAlpha="{alpha}"' if alpha else ""
    return f'        <path android:fillColor="{c}"{a} android:pathData="{d}" />\n'
def stroke(d, c, w, alpha=None, cap="round"):
    a = f' android:strokeAlpha="{alpha}"' if alpha else ""
    return (f'        <path android:strokeColor="{c}" android:strokeWidth="{w}"{a} android:strokeLineCap="{cap}" '
            f'android:strokeLineJoin="round" android:pathData="{d}" />\n')
# Beta (master flavor) gets the same icons with a red "B" badge, so it never looks like the public app.
# They go to app/src/master/res with the same names: Beta's build uses them instead of the main ones.
BETA_BADGE = (
    '        <path android:fillColor="#8B1E3F" android:strokeColor="#FFFFFF" android:strokeWidth="2.5" '
    f'android:pathData="{circ(76,76,13)}" />\n'
    '        <group android:pivotX="53.75" android:pivotY="48" android:scaleX="0.6" android:scaleY="0.6" '
    'android:translateX="22.25" android:translateY="28">\n'
    '            <path android:fillColor="#FFFFFF" android:fillType="evenOdd" android:pathData="M45.5,37H55.5A5.6,5.2 0 0 1 59.8,46A6,6.5 0 0 1 56,59H45.5ZM50,41V45.6H55A2.3,2.3 0 0 0 55,41ZM50,49.4V55H55.8A2.8,2.8 0 0 0 55.8,49.4Z" />\n'
    '        </group>\n')
def fg(body, beta=False):
    # Same drawing as the design mockups (108 frame); shrunk so it sits in the launcher's visible area
    return (HEAD.format(extra="") + '    <group android:scaleX="0.6667" android:scaleY="0.6667" android:pivotX="54" android:pivotY="54">\n'
            + body + (BETA_BADGE if beta else "") + '    </group>\n</vector>\n')
def write(path, s):
    with open(path, "w") as f: f.write(s)
def write2(style, name, body):
    write(f"{dr}/ic_alt_fg_{style}_{name}.xml", fg(body))
    write(f"{bdr}/ic_alt_fg_{style}_{name}.xml", fg(body, beta=True))
for name, c in C.items():
    # backgrounds
    write(f"{dr}/ic_alt_bg_grad_{name}.xml", HEAD.format(extra='\n    xmlns:aapt="http://schemas.android.com/aapt"') +
          '    <path android:pathData="M0,0h108v108h-108z">\n        <aapt:attr name="android:fillColor">\n'
          '            <gradient android:type="linear" android:startX="0" android:startY="0" android:endX="108" android:endY="108">\n'
          f'                <item android:offset="0" android:color="{c["light"]}" />\n'
          f'                <item android:offset="1" android:color="{c["dark"]}" />\n'
          '            </gradient>\n        </aapt:attr>\n    </path>\n</vector>\n')
    write(f"{dr}/ic_alt_bg_pastel_{name}.xml", HEAD.format(extra="") + fill("M0,0h108v108h-108z", c["tint"]) + "</vector>\n")
    # foregrounds
    write2("glow", name, (
        fill(rr(36,32,40,46,11), "#000000", "0.2") + fill(rr(34,28,40,46,11), "#FFFFFF") + fill(rr(39,34,30,17,5), c["dark"]) +
        fill(circ(43,63,4) + circ(65,63,4), c["lamp"])))
    write2("big", name, (
        fill(rr(22,32,64,90,16), "#FFFFFF") + fill(rr(30,42,48,26,7), c["dark"]) +
        fill(circ(37,82,5) + circ(71,82,5), c["lamp"]) + fill(rr(46,80,16,4,2), "#C9D0E0")))
    write2("pastel", name, (
        fill(rr(34,28,40,46,11), c["mid"]) + fill(rr(39,34,30,17,5), c["tint"]) + fill(circ(43,63,4) + circ(65,63,4), c["tint"]) +
        fill(rr(38,72,7,8,2) + rr(63,72,7,8,2), c["deep"])))
    write2("neon", name, (
        stroke(rr(34,28,40,46,11), c["neon"], 9, "0.25") + stroke(rr(34,28,40,46,11), c["neon"], 4.5) +
        stroke("M35,51h38", c["neon"], 4.5, cap="butt") + fill(circ(44,62,3.5) + circ(64,62,3.5), c["neon"]) +
        stroke("M41,74v6M67,74v6", c["neon"], 4.5)))
write(f"{dr}/ic_alt_bg_neon.xml", HEAD.format(extra="") + fill("M0,0h108v108h-108z", "#12141C") + "</vector>\n")
for style in ["glow", "big", "pastel", "neon"]:
    for name in C:
        bg = "ic_alt_bg_neon" if style == "neon" else (f"ic_alt_bg_pastel_{name}" if style == "pastel" else f"ic_alt_bg_grad_{name}")
        write(f"{mm}/ic_launcher_{style}_{name}.xml",
              '<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
              f'    <background android:drawable="@drawable/{bg}" />\n'
              f'    <foreground android:drawable="@drawable/ic_alt_fg_{style}_{name}" />\n'
              '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n</adaptive-icon>\n')
# manifest aliases
out = []
for style in ["glow", "big", "pastel", "neon"]:
    for name in C:
        cls = "Icon" + style.capitalize() + name.capitalize()
        out.append(f'''        <activity-alias
            android:name=".{cls}"
            android:targetActivity=".MainActivity"
            android:enabled="false"
            android:exported="true"
            android:icon="@mipmap/ic_launcher_{style}_{name}"
            android:roundIcon="@mipmap/ic_launcher_{style}_{name}">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>''')
print("\n".join(out))
