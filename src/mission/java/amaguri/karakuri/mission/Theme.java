package amaguri.karakuri.mission;

import amaguri.karakuri.Stage;

/** 舞台ごとの、扉・屋根・ダクト・支えの素材（MC非依存）。 */
enum Theme {
	MANSION(Mat.PILLAR, Mat.GILT, Mat.COPPER_OLD, Mat.COPPER, Mat.ST_DEEP, Mat.DEEPTILE, Mat.STONEBRICK),
	FOUNDRY(Mat.GIRDER, Mat.RUST, Mat.SOOT, Mat.CINDER, Mat.ST_SOOT, Mat.SOOT, Mat.MUD),
	STATION(Mat.PAINT, Mat.BRASS, Mat.PAINT, Mat.ENAMEL, Mat.ST_PAINT, Mat.PAINT, Mat.ENAMEL);

	final Mat post, sill, ductEdge, duct, eave, roof, prop;

	Theme(Mat post, Mat sill, Mat ductEdge, Mat duct, Mat eave, Mat roof, Mat prop) {
		this.post = post;
		this.sill = sill;
		this.ductEdge = ductEdge;
		this.duct = duct;
		this.eave = eave;
		this.roof = roof;
		this.prop = prop;
	}

	static Theme of(Stage s) {
		return values()[s.ordinal()];
	}
}
