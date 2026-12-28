package amaguri.karakuri.mission;

/**
 * 動く仕掛け（MC非依存）。座標は屋敷の原点から。axis は 0=x 1=y 2=z。
 * GEAR: size=直径, speed=1秒の回転（度）/ PENDULUM: size=長さ, axis=振れる軸 /
 * STEAM: size=噴き上げる高さ / FOOTHOLD: (x,y,z) から axis の向きに reach だけ往復する 3×3 の足場 /
 * LOAD: 足場と同じ動きの吊り荷。size=鎖の長さ / HAMMER: 底の中心。size=幅, reach=持ち上がる高さ /
 * LIFT: 昇降台。size=幅, reach=上がる高さ / CARGO: 帯の上を流れる荷。axis の向きに reach / SAIL: 風車。size=直径 / GUST: 吹きやまない風。size=高さ /
 * BEAM: 中心から axis の両側へ、合わせて size の長さ。reach は振れ幅（moveAxis の向き）/ BLADE: 水平に回る腕。size=半径。
 */
record Gadget(Kind kind, int room, double x, double y, double z, int axis, double size, double speed, double reach, int moveAxis, int phase) {
	enum Kind { GEAR, PENDULUM, STEAM, FOOTHOLD, BEAM, BLADE, LOAD, HAMMER, LIFT, CARGO, SAIL, GUST }
}
