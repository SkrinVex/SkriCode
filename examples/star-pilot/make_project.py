"""Собирает star-pilot.skripts: project.json + спрайты + звуки из build/ (см. make_assets.py)."""
import json, os, uuid, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
BUILD = os.path.join(HERE, "build")
uid = lambda: str(uuid.uuid4())

def b(type_, **params):
    return {"type": type_, "params": {k: str(v) for k, v in params.items()}, "id": uid()}

class Pair:
    """Парные блоки: if/else/if_close, wait_open/wait_close."""
    def __init__(self): self.id = uid()
    def open(self, type_, **p): x = b(type_, **p); x["pairId"] = self.id; return x
    def mid(self, type_): x = b(type_); x["pairId"] = self.id; return x

def if_(left, op, right, then, else_=None):
    p = Pair()
    out = [p.open("if_open", left=left, op=op, right=right), *then]
    if else_ is not None:
        out += [p.mid("else_block"), *else_]
    return out + [p.mid("if_close")]

def every(seconds, body, count=0):
    p = Pair()
    return [p.open("wait_open", seconds=seconds, count=count), *body, p.mid("wait_close")]

def script(name, blocks, event="ON_START", target="", local=()):
    return {"id": uid(), "name": name, "event": event, "eventTarget": target, "blocks": blocks,
            "localVars": [{"name": n, "scope": "LOCAL", "value": v} for n, v in local]}

def scene(name, scripts):
    return {"id": uid(), "name": name, "scripts": scripts}

BG = "#070A1A"
warp = lambda: b("particle_emitter", name="warp", target="", x=0, y=0, rate=40, count=2, speed=420,
                 sizeStart=2, sizeEnd=9, colorStart="#1E293B", colorEnd="#E0F2FE", lifetime=2.2, gravity=0)
button = lambda name, text, y, color: b("sim_button", name=name, text=text, x=0, y=y, width=460, height=130,
                                        radius=65, color=color, textColor="#FFFFFF", size=24, bold="true")
tap = lambda target, scene_name: script(f"Кнопка «{target}»", [
    b("sound_play", sound="click", volume=0.8, loop="false", rate=1.0),
    b("scene_switch", scene=scene_name)], event="ON_TAP", target=target)

# ───────────────────────── Сцена «Меню» ─────────────────────────
menu = scene("Меню", [
    script("Экран меню", [
        b("comment", text="Звёздный пилот — главное меню. Рекорд хранится через «Загрузить переменную»."),
        b("sim_bg_color", color=BG),
        b("music_play", sound="music", volume=0.45, loop="true"),
        warp(),
        b("sim_text", name="title", text="ЗВЁЗДНЫЙ ПИЛОТ", x=0, y=520, width=900, height=120, size=40, bold="true", textColor="#F0ABFC"),
        b("sim_text", name="subtitle", text="уклоняйся от астероидов · собирай звёзды", x=0, y=420, width=900, height=60, size=16, bold="false", textColor="#94A3B8"),
        b("sim_sprite", name="logo", sprite="ship", x=0, y=150, width=180, height=210, alpha=1.0),
        b("particle_emitter", name="logo_fire", target="logo", x=0, y=0, rate=30, count=2, speed=90, sizeStart=16, sizeEnd=2,
          colorStart="#38BDF8", colorEnd="#F472B6", lifetime=0.5, gravity=-500),
        b("load_var", key="best", var="best", default=0, encrypt="false"),
        b("sim_text", name="best_txt", text="Рекорд: {best}", x=0, y=-120, width=700, height=70, size=22, bold="true", textColor="#FACC15"),
        button("play", "Играть", -330, "#DB2777"),
        b("comment", text="Покачивание кораблика: таймер без конца + синус."),
        b("set_var", name="t", value=0),
        *every(0.03, [
            b("set_var", name="t", value="{t} + 6"),
            b("sim_move", name="logo", mode="instant", x=0, y="150 + $sin({t}) * 25"),
            b("sim_rotate", name="logo", mode="instant", angle="$sin({t} * 0.5) * 8"),
        ]),
    ]),
    tap("play", "Космос"),
])

# ───────────────────────── Сцена «Космос» ─────────────────────────
SHIP_Y = "$screenBottom + 420"
space_start = script("Старт уровня", [
    b("comment", text="Сброс счёта и создание игрока, стен и интерфейса."),
    b("set_var", name="score", value=0),
    b("set_var", name="lives", value=3),
    b("set_var", name="n", value=0),
    b("set_var", name="speed", value=6),
    b("set_var", name="newrec", value=0),
    b("sim_bg_color", color=BG),
    b("music_play", sound="music", volume=0.45, loop="true"),
    warp(),
    # Игрок
    b("sim_sprite", name="ship", sprite="ship", x=0, y=SHIP_Y, width=120, height=140, alpha=1.0),
    b("sim_hitbox", name="ship", type="manual", points="0,62;50,-58;-50,-58"),
    b("sim_physics", name="ship", gravity=0, static="false", bounciness=0, mass=20, vx=0, vy=0),
    b("particle_emitter", name="engine", target="ship", x=0, y=0, rate=40, count=2, speed=110, sizeStart=14, sizeEnd=2,
      colorStart="#38BDF8", colorEnd="#F472B6", lifetime=0.45, gravity=-600),
    b("sim_layer", name="ship", layer=5),
    # Невидимые стены: корабль не улетит за экран, а «пол» убирает пролетевшие камни
    b("sim_create", name="wall_l", x="$screenLeft - 60", y=0, width=120, height=6000, radius=0, color=BG),
    b("sim_create", name="wall_r", x="$screenRight + 60", y=0, width=120, height=6000, radius=0, color=BG),
    b("sim_create", name="wall_t", x=0, y="$screenTop - 260", width=6000, height=120, radius=0, color=BG),
    b("sim_create", name="floor", x=0, y="$screenBottom - 60", width=6000, height=120, radius=0, color=BG),
    b("set_tag", object="wall_l,wall_r,wall_t", tag="wall"),
    b("sim_physics", name="wall_l,wall_r,wall_t,floor", gravity=0, static="true", bounciness=0, mass=1, vx=0, vy=0),
    # Управление
    b("sim_joystick", name="joy", x=0, y="$screenBottom + 190", baseRadius=120, knobRadius=50,
      baseColor="#1E293B", knobColor="#38BDF8", target="ship", speed=11, directional="true"),
    # Интерфейс
    b("sim_text", name="score_txt", text="★ {score}", x="$screenLeft + 170", y="$screenTop - 110", width=320, height=80, size=26, bold="true", textColor="#FACC15"),
    b("sim_text", name="lives_txt", text="♥ {lives}", x="$screenRight - 170", y="$screenTop - 110", width=320, height=80, size=26, bold="true", textColor="#FB7185"),
    b("sim_layer", name="score_txt,lives_txt", layer=10),
])

def spawn(kind, sprite, size, speed_expr, extra=()):
    return [
        b("set_var", name="nm", value=f"{kind}{{n}}"),
        b("sim_sprite", name="{nm}", sprite=sprite, x="$rand($screenLeft + 90, $screenRight - 90)", y="$screenTop + 150",
          width=size, height=size, alpha=1.0),
        b("set_tag", object="{nm}", tag=kind),
        b("sim_no_collision", name="{nm}", ignore="'rock,star,wall'"),
        b("sim_physics", name="{nm}", gravity=0, static="false", bounciness=0, mass=1, vx="$rand(-2, 2)", vy=speed_expr),
        b("table_set", table="kinds", key="{nm}", value=f"'{kind}'"),
        *extra,
    ]

spawner = script("Метеоритный дождь", [
    b("comment", text="Каждые 0.55 с: 75% — астероид, 25% — звезда. Скорость постепенно растёт."),
    *every(0.55, [
        b("set_var", name="n", value="{n} + 1"),
        b("set_var", name="roll", value="$rand(1, 100)"),
        *if_("{roll}", "<=", "25",
             spawn("star", "star", 80, "0 - {speed} * 0.8"),
             [b("set_var", name="sz", value="$rand(90, 170)"),
              *spawn("rock", "rock", "{sz}", "0 - {speed} - $rand(0, 3)",
                     [b("sim_rotate", name="{nm}", mode="instant", angle="$rand(0, 359)")])]),
        b("set_var", name="speed", value="$min({speed} + 0.06, 18)"),
    ]),
], local=[("roll", "0"), ("sz", "0"), ("nm", "")])

hit = script("Корабль столкнулся", [
    b("table_get", table="kinds", key="{collision_other}", var="kind"),
    *if_("{kind}", "==", "'star'", [
        b("table_set", table="kinds", key="{collision_other}", value="'done'"),
        b("sim_delete", name="{collision_other}"),
        b("set_var", name="score", value="{score} + 1"),
        b("sim_update_text", name="score_txt", text="★ {score}"),
        b("sound_play", sound="coin", volume=0.7, loop="false", rate=1.0),
        b("particle_burst", x="{collision_x}", y="{collision_y}", count=30, colorStart="#FEF08A", colorEnd="#F59E0B",
          speed=320, sizeStart=14, sizeEnd=2, lifetime=0.5, gravity=0),
    ]),
    *if_("{kind}", "==", "'rock'", [
        b("table_set", table="kinds", key="{collision_other}", value="'done'"),
        b("sim_delete", name="{collision_other}"),
        b("sim_physics", name="ship", gravity=0, static="false", bounciness=0, mass=20, vx=0, vy=0),
        b("set_var", name="lives", value="{lives} - 1"),
        b("sim_update_text", name="lives_txt", text="♥ {lives}"),
        b("sound_play", sound="boom", volume=0.9, loop="false", rate=1.0),
        b("screen_shake", intensity=28, duration=0.35),
        b("screen_flash", color="#EF4444", duration=0.25),
        b("particle_burst", x="{collision_x}", y="{collision_y}", count=60, colorStart="#FDBA74", colorEnd="#57534E",
          speed=420, sizeStart=20, sizeEnd=3, lifetime=0.8, gravity=0),
        *if_("{lives}", "<=", "0", [
            *if_("{score}", ">", "{best}", [
                b("set_var", name="best", value="{score}"),
                b("set_var", name="newrec", value=1),
                b("save_var", key="best", value="{best}", encrypt="false"),
            ]),
            b("scene_switch", scene="Финал"),
        ]),
    ]),
], event="ON_COLLISION", target="ship", local=[("kind", "")])

floor = script("Уборка за экраном", [
    b("comment", text="Всё, что пролетело мимо, удаляется, когда касается невидимого пола."),
    b("table_get", table="kinds", key="{collision_other}", var="kind"),
    *if_("{kind}", "==", "'rock'", [b("table_set", table="kinds", key="{collision_other}", value="'done'"),
                                   b("sim_delete", name="{collision_other}")]),
    *if_("{kind}", "==", "'star'", [b("table_set", table="kinds", key="{collision_other}", value="'done'"),
                                   b("sim_delete", name="{collision_other}")]),
], event="ON_COLLISION", target="floor", local=[("kind", "")])

space = scene("Космос", [space_start, spawner, hit, floor])

# ───────────────────────── Сцена «Финал» ─────────────────────────
final = scene("Финал", [
    script("Итоги", [
        b("sim_bg_color", color="#1A0B1F"),
        b("music_play", sound="music", volume=0.3, loop="true"),
        warp(),
        b("sim_text", name="over", text="КОРАБЛЬ ПОДБИТ", x=0, y=480, width=900, height=110, size=36, bold="true", textColor="#FB7185"),
        b("sim_text", name="res", text="Звёзд собрано: {score}", x=0, y=300, width=900, height=80, size=26, bold="true", textColor="#FACC15"),
        b("sim_text", name="best_txt", text="Рекорд: {best}", x=0, y=200, width=900, height=70, size=20, bold="false", textColor="#E2E8F0"),
        *if_("{newrec}", "==", "1", [
            b("sim_text", name="rec", text="НОВЫЙ РЕКОРД!", x=0, y=80, width=900, height=80, size=28, bold="true", textColor="#4ADE80"),
            *[b("particle_emitter", name=f"confetti{i}", target="", x=x, y=80, rate=14, count=3, speed=260, sizeStart=14, sizeEnd=4,
                colorStart="#4ADE80", colorEnd="#F472B6", lifetime=1.0, gravity=-400) for i, x in ((1, -400), (2, 400))],
        ]),
        button("again", "Ещё раз", -200, "#DB2777"),
        button("tomenu", "В меню", -380, "#334155"),
    ]),
    tap("again", "Космос"),
    tap("tomenu", "Меню"),
])

assets = json.load(open(os.path.join(BUILD, "assets.json")))
project = {
    "id": "9d1c5e2a-5f4b-4c55-a7b1-5a7e57a2b001",
    "name": "Звёздный пилот",
    "schemaVersion": 2,
    "orientation": "PORTRAIT",
    "appLabel": "Звёздный пилот",
    "versionName": "1.0", "versionCode": 1,
    "scenes": [menu, space, final],
    "activeSceneId": menu["id"],
    "globalVars": [{"name": n, "scope": "GLOBAL", "value": "0"} for n in
                   ["score", "lives", "best", "n", "speed", "newrec", "t"]],
    "globalTags": [{"name": t, "scope": "GLOBAL"} for t in ["rock", "star", "wall"]],
    "globalTables": [{"name": "kinds", "scope": "GLOBAL", "entries": {}}],
    "sprites": [{"name": k, "fileName": f"{k}.png", "width": w, "height": h} for k, (w, h) in assets["sprites"].items()],
    "sounds": [{"name": k, "fileName": f"{k}.wav", **v} for k, v in assets["sounds"].items()],
}
out = os.path.join(HERE, "star-pilot.skripts")
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    z.writestr("project.json", json.dumps({"formatVersion": 2, "appVersion": "2.3", "project": project}, ensure_ascii=False, indent=1))
    for s in project["sprites"]: z.write(os.path.join(BUILD, "sprites", s["fileName"]), "sprites/" + s["fileName"])
    for s in project["sounds"]: z.write(os.path.join(BUILD, "sounds", s["fileName"]), "sounds/" + s["fileName"])
print(out, os.path.getsize(out))
