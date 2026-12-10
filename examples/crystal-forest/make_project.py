"""Собирает crystal-forest.skripts: project.json + спрайты + звуки из build/ (см. make_assets.py)."""
import json, os, uuid, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
BUILD = os.path.join(HERE, "build")
uid = lambda: str(uuid.uuid4())

def b(type_, children=None, **params):
    x = {"type": type_, "params": {k: str(v) for k, v in params.items()}, "id": uid()}
    if children: x["children"] = children
    return x

def pair(open_type, body, mid=None, **p):
    pid = uid()
    o = b(open_type, **p); o["pairId"] = pid
    out = [o, *body]
    if mid is not None:
        e = b("else_block"); e["pairId"] = pid; out += [e, *mid]
    close = {"if_open": "if_close", "wait_open": "wait_close", "for_loop_open": "for_loop_close"}[open_type]
    c = b(close); c["pairId"] = pid
    return out + [c]

if_ = lambda l, op, r, then, else_=None: pair("if_open", then, else_, left=l, op=op, right=r)
every = lambda sec, body, count=0: pair("wait_open", body, seconds=sec, count=count)
repeat = lambda n, body: pair("for_loop_open", body, count=n)
call = lambda name, *args: b("call_func", name=name, args=", ".join(str(a) for a in args), return_var="")
modify = lambda name, **props: b("sim_modify", name=name, children={"props": [b("modify_prop", prop=k, value=v) for k, v in props.items()]})
sv = lambda name, value: b("set_var", name=name, value=value)
comment = lambda text: b("comment", text=text)

def script(name, blocks, event="ON_START", target="", local=(), params=None):
    s = {"id": uid(), "name": name, "event": event, "eventTarget": target, "blocks": blocks,
         "localVars": [{"name": n, "scope": "LOCAL", "value": v} for n, v in local]}
    if params: s["functionParams"] = params
    return s

def scene(name, scripts):
    return {"id": uid(), "name": name, "scripts": scripts}

HALF_W = "$screenWidth * 540 / $screenHeight"   # половина видимой ширины мира при высоте 1080

def fit(bounds=False):
    """Мир рассчитан на высоту 1080: камера масштабирует его под любой экран, интерфейс (тег ui) не масштабируется."""
    out = [b("camera_zoom", name="cam", zoom="$screenHeight / 1080", smoothing=1)]
    if bounds:
        out.append(b("camera_bounds", minX=f"-960 + {HALF_W}", maxX=f"{{levelEnd}} - {HALF_W}", minY=0, maxY=300))
    return out

def sky(target="", tiles=3):
    """Фон — бесшовные плитки 1920×1080 в мире, от x = −1920 вправо; выше них — цвет фона."""
    return [b("sim_bg_color", color="#38BDF8"),
            *repeat(tiles, [b("sim_sprite", name="sky{i}", sprite="forest_bg", x="-1920 + {i} * 1920", y=0,
                              width=1926, height=1080, alpha=1.0),
                            b("sim_layer", name="sky{i}", layer=-100)]),
            b("sim_camera", name="cam", target=target, smoothing=0.12, ui_tags="ui", enabled="true"),
            *fit(bounds=bool(target))]

music = lambda vol=0.4: b("music_play", sound="forest_music", volume=vol, loop="true")
button = lambda name, text, x, y, color, w=440, h=120, size=26: b(
    "sim_button", name=name, text=text, x=x, y=y, width=w, height=h, radius=h // 2, color=color, textColor="#FFFFFF", size=size, bold="true")
click = lambda: b("sound_play", sound="click", volume=0.7, loop="false", rate=1.0)
new_game = lambda: [sv("level", 1), sv("lives", 3), sv("gems", 0)]

# ═════════════════════════ Функции постройки уровня ═════════════════════════
# Объекты получают имена g1, g2… / c1… / e1… и запись в таблице kinds — по ней
# скрипт столкновения героя понимает, во что он врезался.
f_platform = script("Платформа", [
    sv("gid", "{gid} + 1"),
    b("sim_create", name="g{gid}", x="{px}", y="{py}", width="{pw}", height=80, radius=14, color="#7C4A2D"),
    b("sim_create", name="gt{gid}", x="{px}", y="{py} + 34", width="{pw}", height=22, radius=11, color="#4ADE80"),
    b("sim_physics", name="g{gid}", gravity=0, static="true", bounciness=0, mass=1, vx=0, vy=0),
    b("set_tag", object="g{gid}", tag="ground"),
    b("table_set", table="kinds", key="g{gid}", value="'ground'"),
], event="FUNCTION", params=["px", "py", "pw"])

f_gem = script("Кристалл", [
    sv("cid", "{cid} + 1"),
    b("sim_sprite", name="c{cid}", sprite="gem", x="{px}", y="{py}", width=64, height=64, alpha=1.0),
    b("sim_physics", name="c{cid}", gravity=0, static="false", bounciness=0, mass=0.05, vx=0, vy=0),
    b("sim_no_collision", name="c{cid}", ignore="'ground,edge,enemy,spike,gem'"),
    b("table_set", table="kinds", key="c{cid}", value="'gem'"),
], event="FUNCTION", params=["px", "py"])

f_slime = script("Слизень", [
    comment("Слизень ходит между двумя невидимыми стенками (тег edge), герой их не замечает."),
    sv("eid", "{eid} + 1"),
    b("sim_sprite", name="e{eid}", sprite="slime", x="{px}", y="{py}", width=110, height=80, alpha=1.0),
    b("anim_play", name="e{eid}", sprite="slime", cols=2, rows=1, startFrame=0, endFrame=0, fps=4, loop="true",
      offsetX=0, offsetY=0, spacingX=0, spacingY=0, frameW=0, frameH=0),
    b("sim_physics", name="e{eid}", gravity=-30, static="false", bounciness=0, mass=1, vx=2.5, vy=0),
    b("sim_no_collision", name="e{eid}", ignore="'gem,spike'"),
    b("table_set", table="kinds", key="e{eid}", value="'enemy'"),
    b("table_set", table="edir", key="e{eid}", value=1),
    b("sim_create", name="el{eid}", x="{px} - {pr}", y="{py}", width=20, height=240, radius=0, color="#00000000"),
    b("sim_create", name="er{eid}", x="{px} + {pr}", y="{py}", width=20, height=240, radius=0, color="#00000000"),
    b("sim_physics", name="el{eid},er{eid}", gravity=0, static="true", bounciness=0, mass=1, vx=0, vy=0),
    b("set_tag", object="el{eid},er{eid}", tag="edge"),
], event="FUNCTION", params=["px", "py", "pr"])

f_spikes = script("Шипы", [
    *repeat("{pn}", [
        sv("sid", "{sid} + 1"),
        b("sim_sprite", name="s{sid}", sprite="spike", x="{px} + {i} * 60", y="{py}", width=60, height=50, alpha=1.0),
        b("sim_hitbox", name="s{sid}", type="manual", points="0,12;22,-25;-22,-25"),
        b("sim_physics", name="s{sid}", gravity=0, static="true", bounciness=0, mass=1, vx=0, vy=0),
        b("table_set", table="kinds", key="s{sid}", value="'spike'"),
    ]),
], event="FUNCTION", params=["px", "py", "pn"])

f_flag = script("Флажок", [
    sv("fid", "{fid} + 1"),
    b("sim_sprite", name="f{fid}", sprite="flag", x="{px}", y="{py}", width=80, height=140, alpha=1.0),
    b("sim_physics", name="f{fid}", gravity=0, static="true", bounciness=0, mass=1, vx=0, vy=0),
    b("table_set", table="kinds", key="f{fid}", value="'flag'"),
], event="FUNCTION", params=["px", "py"])

f_portal = script("Портал", [
    b("sim_sprite", name="portal", sprite="portal", x="{px}", y="{py}", width=140, height=180, alpha=1.0),
    b("sim_physics", name="portal", gravity=0, static="true", bounciness=0, mass=1, vx=0, vy=0),
    b("table_set", table="kinds", key="portal", value="'goal'"),
    b("particle_emitter", name="portal_fx", target="portal", x=0, y=0, rate=25, count=2, speed=120, sizeStart=14, sizeEnd=2,
      colorStart="#F0ABFC", colorEnd="#7C3AED", lifetime=0.8, gravity=60),
], event="FUNCTION", params=["px", "py"])

f_hurt = script("Урон", [
    comment("force = 1 — урон даже во время неуязвимости (падение в пропасть)."),
    sv("hit", 0),
    *if_("{inv}", "<=", "0", [sv("hit", 1)]),
    *if_("{force}", "==", "1", [sv("hit", 1)]),
    *if_("{hit}", "==", "1", [
        sv("lives", "{lives} - 1"),
        b("sim_update_text", name="hud_lives", text="♥ {lives}"),
        b("sound_play", sound="hurt", volume=0.9, loop="false", rate=1.0),
        b("screen_shake", intensity=22, duration=0.3),
        b("screen_flash", color="#EF4444", duration=0.25),
        *if_("{lives}", "<=", "0", [
            sv("win", 0),
            b("scene_switch", scene="Финал"),
        ], [
            sv("inv", 75),
            b("sim_move", name="hero", mode="instant", x="{cpx}", y="{cpy}"),
            modify("hero", physics_vx=0, physics_vy=0),
        ]),
    ]),
], event="FUNCTION", local=[("hit", "0")], params=["force"])

# ═════════════════════════ Уровни ═════════════════════════
def P(left, top, w): return call("Платформа", left + w / 2, top - 40, w)
def G(x, y): return call("Кристалл", x, y)
def S(x, top, r): return call("Слизень", x, top + 40, r)
def K(left, top, n): return call("Шипы", left + 30, top + 25, n)
def F(x, top): return call("Флажок", x, top + 70)
def END(x, top): return call("Портал", x, top + 90)

LEVELS = {
    1: (5200, [
        P(-960, -360, 2200), G(-300, -250), G(-150, -250), G(0, -250),
        P(700, -150, 350), G(875, -50),
        P(1500, -360, 1300), S(2050, -360, 400), G(1950, -150), G(2150, -150), F(2650, -360),
        P(3050, -360, 2150), K(3500, -360, 3), G(3590, -130), K(4200, -360, 2), G(4260, -130), G(4600, -250),
        END(4950, -360),
    ]),
    2: (6400, [
        P(-960, -360, 1700), G(200, -250), G(400, -250),
        P(950, -250, 400), G(1150, -140), P(1550, -150, 400), G(1750, -40),
        P(2150, -300, 1200), S(2750, -300, 450), G(2600, -100), G(2900, -100), F(3200, -300),
        P(3550, -360, 600), K(3800, -360, 2), G(3860, -130),
        P(4400, -200, 350), G(4575, -90),
        P(4950, -360, 1450), S(5400, -360, 300), K(5800, -360, 2), G(5860, -130), END(6200, -360),
    ]),
    3: (7400, [
        P(-960, -360, 1400), K(150, -360, 2), G(210, -130),
        P(650, -250, 250), G(775, -140), P(1100, -100, 250), G(1225, 10), P(1550, 50, 250), G(1675, 160),
        P(2000, -100, 900), S(2450, -100, 350), G(2450, 100), F(2800, -100),
        P(3150, -360, 1500), S(3450, -360, 250), K(3745, -360, 1), S(4150, -360, 300), G(3775, -120), G(4150, -150),
        P(4900, -200, 300), G(5050, -90), P(5400, -50, 300), G(5550, 60), P(5900, -200, 300), G(6050, -90),
        P(6400, -360, 1000), END(7150, -360),
    ]),
}

level_blocks = []
for n, (end, calls) in LEVELS.items():
    level_blocks += if_("{level}", "==", str(n), [comment(f"Уровень {n}"), sv("levelEnd", end), *calls])

build = script("Сборка уровня", [
    comment("Строит уровень по номеру {level} вызовами функций (см. скрипты-функции этой сцены)."),
    music(),
    *[sv(v, 0) for v in ("gid", "cid", "eid", "sid", "fid", "holdL", "holdR", "holdJ", "inv", "tick")],
    b("sim_sprite", name="hero", sprite="hero", x=-700, y=-250, width=90, height=110, alpha=1.0),
    b("sim_hitbox", name="hero", type="manual", points="-34,-55;34,-55;34,40;-34,40"),
    b("sim_physics", name="hero", gravity=-30, static="false", bounciness=0, mass=1, vx=0, vy=0),
    b("set_tag", object="hero", tag="hero"),
    b("sim_no_collision", name="hero", ignore="'edge'"),
    b("sim_layer", name="hero", layer=5),
    sv("cpx", -700), sv("cpy", -250),
    *level_blocks,
    comment("Камера следит за героем; объекты с тегом ui остаются на месте (интерфейс)."),
    *sky("hero", tiles=6),
    b("sim_text", name="hud_gems", text="◆ {gems}", x="$screenLeft + 140", y="$screenTop - 70", width=260, height=80, size=26, bold="true", textColor="#FFFFFF"),
    b("sim_text", name="hud_level", text="Уровень {level} из 3", x=0, y="$screenTop - 70", width=500, height=80, size=22, bold="true", textColor="#FFFFFF"),
    b("sim_text", name="hud_lives", text="♥ {lives}", x="$screenRight - 140", y="$screenTop - 70", width=260, height=80, size=26, bold="true", textColor="#FFE4E6"),
    button("btnL", "◀", "$screenLeft + 150", "$screenBottom + 150", "#55FFFFFF", 190, 190, 40),
    button("btnR", "▶", "$screenLeft + 380", "$screenBottom + 150", "#55FFFFFF", 190, 190, 40),
    button("btnJ", "▲", "$screenRight - 170", "$screenBottom + 150", "#55FFFFFF", 210, 210, 40),
    b("sim_text", name="banner", text="Уровень {level}", x=0, y=150, width=900, height=140, size=56, bold="true", textColor="#FFFFFF"),
    b("set_tag", object="hud_gems,hud_level,hud_lives,btnL,btnR,btnJ,banner", tag="ui"),
    b("sim_layer", name="hud_gems,hud_level,hud_lives,btnL,btnR,btnJ,banner", layer=50),
])

loop = script("Игровой цикл", [
    comment("Каждые 20 мс: управление, прыжок, мигание после урона, падение в пропасть, патруль слизней."),
    *every(0.02, [
        sv("holdL", "$max({holdL} - 1, 0)"), sv("holdR", "$max({holdR} - 1, 0)"), sv("holdJ", "$max({holdJ} - 1, 0)"),
        sv("dir", 0),
        *if_("{holdR}", ">", "0", [sv("dir", "{dir} + 1")]),
        *if_("{holdL}", ">", "0", [sv("dir", "{dir} - 1")]),
        sv("vy", "$objVy('hero')"),
        *if_("{holdJ}", ">", "0", [
            *if_("$abs({vy})", "<", "0.05", [sv("vy", 16), b("sound_play", sound="jump", volume=0.6, loop="false", rate=1.0)]),
        ]),
        *if_("{vy}", "<", "-18", [sv("vy", -18)]),
        modify("hero", physics_vx="{dir} * 7", physics_vy="{vy}"),
        *if_("{inv}", ">", "0", [
            sv("inv", "{inv} - 1"),
            modify("hero", spriteAlpha="0.25 + $mod($floor({inv} / 4), 2) * 0.75"),
        ], [modify("hero", spriteAlpha=1)]),
        *if_("$objY('hero')", "<", "-1200", [call("Урон", 1)]),
        sv("tick", "{tick} + 1"),
        *if_("$mod({tick}, 25)", "==", "0", fit(bounds=True)),
        *if_("$mod({tick}, 5)", "==", "0", [
            *repeat("{eid}", [
                sv("idx", "{i} + 1"),
                b("table_get", table="kinds", key="e{idx}", var="k"),
                *if_("{k}", "==", "'enemy'", [
                    *if_("$abs($objVx(e{idx}))", "<", "0.1", [
                        b("table_get", table="edir", key="e{idx}", var="d"),
                        sv("d", "0 - {d}"),
                        b("table_set", table="edir", key="e{idx}", value="{d}"),
                        modify("e{idx}", physics_vx="{d} * 2.5"),
                    ]),
                ]),
            ]),
        ]),
    ]),
], local=[("dir", "0"), ("vy", "0"), ("idx", "0"), ("k", ""), ("d", "1")])

banner = script("Заставка", [
    sv("ba", 1),
    *every(1.2, [], count=1),
    *every(0.04, [sv("ba", "{ba} - 0.05"), b("sim_alpha", name="banner", alpha="$max({ba}, 0)")], count=20),
    b("sim_delete", name="banner"),
], local=[("ba", "1")])

hold = lambda btn, var: script(f"Кнопка {btn}", [sv(var, 4)], event="ON_HOLD", target=btn)

hero_hit = script("Герой столкнулся", [
    b("table_get", table="kinds", key="{collision_other}", var="k"),
    *if_("{k}", "==", "'gem'", [
        b("table_set", table="kinds", key="{collision_other}", value="'done'"),
        b("sim_delete", name="{collision_other}"),
        sv("gems", "{gems} + 1"),
        b("sim_update_text", name="hud_gems", text="◆ {gems}"),
        b("sound_play", sound="gem", volume=0.7, loop="false", rate=1.0),
        b("particle_burst", x="{collision_x}", y="{collision_y}", count=25, colorStart="#A5F3FC", colorEnd="#0891B2",
          speed=260, sizeStart=12, sizeEnd=2, lifetime=0.45, gravity=0),
    ]),
    *if_("{k}", "==", "'enemy'", [
        comment("Сверху — раздавили слизня, сбоку — получили урон."),
        *if_("{collision_self_y}", ">", "{collision_y} + 40", [
            b("table_set", table="kinds", key="{collision_other}", value="'done'"),
            b("sim_delete", name="{collision_other}"),
            modify("hero", physics_vy=13),
            b("sound_play", sound="stomp", volume=0.8, loop="false", rate=1.0),
            b("particle_burst", x="{collision_x}", y="{collision_y}", count=35, colorStart="#E9D5FF", colorEnd="#7E22CE",
              speed=300, sizeStart=16, sizeEnd=3, lifetime=0.6, gravity=-300),
        ], [call("Урон", 0)]),
    ]),
    *if_("{k}", "==", "'spike'", [call("Урон", 0)]),
    *if_("{k}", "==", "'flag'", [
        b("table_set", table="kinds", key="{collision_other}", value="'done'"),
        modify("{collision_other}", sprite="flag_on"),
        b("sim_no_collision", name="{collision_other}", ignore="'hero'"),
        sv("cpx", "{collision_x}"), sv("cpy", "{collision_y} + 40"),
        b("sound_play", sound="checkpoint", volume=0.8, loop="false", rate=1.0),
        b("particle_burst", x="{collision_x}", y="{collision_y} + 40", count=30, colorStart="#BBF7D0", colorEnd="#16A34A",
          speed=240, sizeStart=12, sizeEnd=2, lifetime=0.6, gravity=-200),
    ]),
    *if_("{k}", "==", "'goal'", [
        b("table_set", table="kinds", key="portal", value="'done'"),
        b("sound_play", sound="win", volume=0.9, loop="false", rate=1.0),
        b("screen_flash", color="#FFFFFF", duration=0.4),
        sv("level", "{level} + 1"),
        *if_("{level}", ">", "3", [sv("win", 1), b("scene_switch", scene="Финал")],
             [b("scene_switch", scene="Уровень")]),
    ]),
], event="ON_COLLISION", target="hero", local=[("k", "")])

level_scene = scene("Уровень", [build, loop, banner, hold("btnL", "holdL"), hold("btnR", "holdR"), hold("btnJ", "holdJ"),
                                hero_hit, f_platform, f_gem, f_slime, f_spikes, f_flag, f_portal, f_hurt])

# ═════════════════════════ Меню ═════════════════════════
menu = scene("Меню", [
    script("Экран меню", [
        music(), *sky(),
        b("sim_text", name="title", text="КРИСТАЛЬНЫЙ ЛЕС", x=0, y=340, width=1400, height=150, size=60, bold="true", textColor="#FFFFFF"),
        b("sim_text", name="sub", text="3 уровня · кристаллы · слизни · шипы", x=0, y=240, width=1200, height=70, size=22, bold="false", textColor="#F0F9FF"),
        comment("Прыгающий герой — физика с упругостью 1 на статичном полу."),
        b("sim_sprite", name="mhero", sprite="hero", x=-520, y=100, width=135, height=165, alpha=1.0),
        b("sim_create", name="mfloor", x=-520, y=-260, width=360, height=40, radius=20, color="#4ADE80"),
        b("sim_physics", name="mfloor", gravity=0, static="true", bounciness=1, mass=1, vx=0, vy=0),
        b("sim_physics", name="mhero", gravity=-30, static="false", bounciness=1, mass=1, vx=0, vy=0),
        b("sim_sprite", name="mgem", sprite="gem", x=520, y=-60, width=150, height=150, alpha=1.0),
        b("particle_emitter", name="mgem_fx", target="mgem", x=0, y=0, rate=20, count=2, speed=140, sizeStart=12, sizeEnd=2,
          colorStart="#A5F3FC", colorEnd="#0891B2", lifetime=0.7, gravity=0),
        b("load_var", key="best_gems", var="best", default=0, encrypt="false"),
        b("sim_text", name="best_txt", text="Рекорд: {best} ◆", x=0, y=120, width=700, height=70, size=24, bold="true", textColor="#FEF08A"),
        button("play", "Играть", 0, -60, "#EA580C"),
        button("howto", "Как играть", 0, -220, "#0EA5E9"),
        b("sim_text", name="help_txt", text="◀ ▶ — бег   ▲ — прыжок   Прыгай на слизней сверху   Флажок — точка сохранения",
          x=0, y=-380, width=1700, height=80, size=20, bold="false", textColor="#FFFFFF"),
        b("sim_hide", name="help_txt"),
        sv("help", 0),
        comment("Вращение кристалла: бесконечный таймер."),
        *every(0.03, [*fit(), sv("t", "{t} + 4"), b("sim_rotate", name="mgem", mode="instant", angle="$sin({t}) * 15"),
                      b("sim_move", name="mgem", mode="instant", x=520, y="-60 + $sin({t} * 2) * 20")]),
    ], local=[("t", "0")]),
    script("Кнопка «Играть»", [click(), *new_game(), b("scene_switch", scene="Уровень")], event="ON_TAP", target="play"),
    script("Кнопка «Как играть»", [
        click(),
        *if_("{help}", "==", "0", [b("sim_show", name="help_txt"), sv("help", 1)], [b("sim_hide", name="help_txt"), sv("help", 0)]),
    ], event="ON_TAP", target="howto"),
])

# ═════════════════════════ Финал ═════════════════════════
final = scene("Финал", [
    script("Итоги", [
        music(0.3), *sky(),
        b("load_var", key="best_gems", var="best", default=0, encrypt="false"),
        sv("newrec", 0),
        *if_("{gems}", ">", "{best}", [sv("best", "{gems}"), sv("newrec", 1),
                                       b("save_var", key="best_gems", value="{best}", encrypt="false")]),
        *if_("{win}", "==", "1", [
            b("sim_text", name="title", text="ПОБЕДА!", x=0, y=330, width=1200, height=150, size=72, bold="true", textColor="#FEF08A"),
            *[b("particle_emitter", name=f"conf{i}", target="", x=x, y=420, rate=16, count=3, speed=300, sizeStart=14, sizeEnd=4,
                colorStart="#FDE047", colorEnd="#F472B6", lifetime=1.4, gravity=-350) for i, x in ((1, -700), (2, 700))],
        ], [
            b("sim_text", name="title", text="ИГРА ОКОНЧЕНА", x=0, y=330, width=1200, height=150, size=64, bold="true", textColor="#FFFFFF"),
        ]),
        b("sim_text", name="res", text="Кристаллов собрано: {gems}", x=0, y=200, width=1200, height=80, size=32, bold="true", textColor="#FFFFFF"),
        b("sim_text", name="best_txt", text="Рекорд: {best}", x=0, y=120, width=800, height=60, size=22, bold="false", textColor="#F0F9FF"),
        *if_("{newrec}", "==", "1", [
            b("sim_text", name="rec", text="НОВЫЙ РЕКОРД!", x=0, y=40, width=900, height=80, size=30, bold="true", textColor="#BBF7D0"),
        ]),
        button("again", "Играть снова", 0, -130, "#EA580C"),
        button("tomenu", "В меню", 0, -290, "#0EA5E9"),
        *every(0.5, fit()),
    ]),
    script("Кнопка «Играть снова»", [click(), *new_game(), b("scene_switch", scene="Уровень")], event="ON_TAP", target="again"),
    script("Кнопка «В меню»", [click(), b("scene_switch", scene="Меню")], event="ON_TAP", target="tomenu"),
])

assets = json.load(open(os.path.join(BUILD, "assets.json")))
project = {
    "id": "6b0c7a5e-3c2f-4d0e-9a51-c7f0e57a2b02",
    "name": "Кристальный лес",
    "schemaVersion": 2,
    "orientation": "LANDSCAPE",
    "appLabel": "Кристальный лес", "versionName": "1.0", "versionCode": 1,
    "scenes": [menu, level_scene, final],
    "activeSceneId": menu["id"],
    "globalVars": [{"name": n, "scope": "GLOBAL", "value": v} for n, v in [
        ("level", "1"), ("lives", "3"), ("gems", "0"), ("best", "0"), ("win", "0"), ("newrec", "0"), ("help", "0"),
        ("levelEnd", "5200"), ("cpx", "-700"), ("cpy", "-250"), ("inv", "0"), ("tick", "0"),
        ("holdL", "0"), ("holdR", "0"), ("holdJ", "0"),
        ("gid", "0"), ("cid", "0"), ("eid", "0"), ("sid", "0"), ("fid", "0")]],
    "globalTags": [{"name": t, "scope": "GLOBAL"} for t in ["ui", "hero", "ground", "edge"]],
    "globalTables": [{"name": "kinds", "scope": "GLOBAL", "entries": {}}, {"name": "edir", "scope": "GLOBAL", "entries": {}}],
    "sprites": [{"name": k, "fileName": f"{k}.png", "width": w, "height": h} for k, (w, h) in assets["sprites"].items()],
    "sounds": [{"name": k, "fileName": f"{k}.wav", **v} for k, v in assets["sounds"].items()],
}
out = os.path.join(HERE, "crystal-forest.skripts")
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    z.writestr("project.json", json.dumps({"formatVersion": 2, "appVersion": "2.3", "project": project}, ensure_ascii=False, indent=1))
    for s in project["sprites"]: z.write(os.path.join(BUILD, "sprites", s["fileName"]), "sprites/" + s["fileName"])
    for s in project["sounds"]: z.write(os.path.join(BUILD, "sounds", s["fileName"]), "sounds/" + s["fileName"])
print(out, os.path.getsize(out), "blocks:", sum(len(json.dumps(sc)) for sc in project["scenes"]))
