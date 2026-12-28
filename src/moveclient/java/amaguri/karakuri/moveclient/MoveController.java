package amaguri.karakuri.moveclient;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Stat;
import amaguri.karakuri.move.MoveMath;
import amaguri.karakuri.net.MovePayload;
import amaguri.karakuri.view.Anims;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** 移動技。プレイヤーが動く前（START_CLIENT_TICK）に速度を書き換える。 */
final class MoveController {
	private static LocalPlayer last;
	private static boolean prevJump;
	private static boolean prevShift;
	private static int slideLeft;
	private static Vec3 slideDir = Vec3.ZERO;
	private static boolean bigJump;
	private static Vec3 bigVelocity = Vec3.ZERO;
	private static boolean doubleUsed;
	private static int wallKicks;
	/** 空中で押し始めたジャンプを押し続けている tick 数（地上から押していたら -1）。 */
	private static int airHold = -1;
	private static int glideUsed;
	private static boolean gliding;
	private static int sprintHeld;
	private static int rollLeft;
	private static int rollWait;
	private static Vec3 rollDir = Vec3.ZERO;
	private static boolean hanging;
	private static int hangUsed;
	private static int airTicks;

	private MoveController() {}

	static void cancel() {
		stopGlide();
		stopHang();
		rollLeft = 0;
		slideLeft = 0;
		bigJump = false;
		airHold = -1;
	}

	private static void reset() {
		cancel();
		doubleUsed = false;
		wallKicks = 0;
		glideUsed = 0;
		hangUsed = 0;
	}

	private static void stopHang() {
		if (!hanging) return;
		hanging = false;
		send(8);
	}

	private static void send(int move) {
		if (!ClientPlayNetworking.canSend(MovePayload.TYPE)) return;
		ClientPlayNetworking.send(new MovePayload(move));
		// 通信を待たずに自分の体を動かす。長さは MoveServer と同じ
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) return;
		switch (move) {
			case 0 -> Anims.local(Anim.SLIDE, MoveMath.slideTicks(Loadout.stat(p, Stat.SLIDE_DISTANCE)), 0);
			case 1 -> Anims.local(Anim.BIG_JUMP, MoveMath.airTicks(MoveMath.bigJumpVelocity(Loadout.stat(p, Stat.JUMP_HEIGHT))), 0);
			case 2 -> Anims.local(Anim.DOUBLE_JUMP, MoveMath.DOUBLE_JUMP_ANIM, 0);
			case 3 -> Anims.local(Anim.WALL_KICK, MoveMath.WALL_KICK_ANIM, 0);
			case 4 -> Anims.local(Anim.GLIDE, MoveMath.glideTicks(Loadout.stat(p, Stat.GLIDE_TIME)), 0);
			case 6 -> Anims.local(Anim.ROLL, MoveMath.ROLL_TICKS, 0);
			case 7 -> Anims.local(Anim.HANG, MoveMath.HANG_TICKS - hangUsed, 0);
			case 8 -> Anims.localStop(Anim.HANG);
			default -> Anims.localStop(Anim.GLIDE);
		}
	}

	private static void stopGlide() {
		if (!gliding) return;
		gliding = false;
		send(5);
	}

	static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p != last) {
			last = p;
			gliding = false;
			hanging = false;
			sprintHeld = 0;
			reset();
		}
		if (p == null || mc.level == null || mc.isPaused()) return;

		boolean jump = mc.options.keyJump.isDown();
		boolean shift = mc.options.keyShift.isDown();
		boolean jumpPressed = jump && !prevJump;
		// 切り替え方式では状態が変わった時がキーを押した時（オフにする押下でも滑れる）
		boolean shiftPressed = mc.options.toggleCrouch().get() ? shift != prevShift : shift && !prevShift;
		prevJump = jump;
		prevShift = shift;
		// 受け身: 専用キーか、ダッシュキーを短く押して離した時（切り替え方式では専用キーだけ）
		boolean roll = false;
		while (MoveClientInit.ROLL_KEY.consumeClick()) roll = true;
		if (!mc.options.toggleSprint().get()) {
			if (mc.options.keySprint.isDown()) sprintHeld++;
			else {
				roll |= sprintHeld > 0 && sprintHeld <= MoveMath.ROLL_TAP_TICKS;
				sprintHeld = 0;
			}
		}
		if (rollWait > 0) rollWait--;

		if (p.getAbilities().flying || p.isPassenger() || p.isInWater() || p.isInLava()
			|| p.isFallFlying() || p.isSpectator() || p.onClimbable()
			|| amaguri.karakuri.view.Finisher.busy() || amaguri.karakuri.bossclient.Cinema.active()) {
			reset();
			return;
		}
		if (amaguri.karakuri.outfitclient.KiteRide.steer(mc, p)) {
			reset();
			return;
		}
		if (mc.gui.screen() != null) {
			cancel();
			return;
		}

		boolean ground = p.onGround();
		if (ground) {
			stopGlide();
			doubleUsed = false;
			wallKicks = 0;
			glideUsed = 0;
			airHold = -1;
			bigJump = false;
			stopHang();
			hangUsed = 0;
		}
		airTicks = ground ? 0 : airTicks + 1;

		if (roll && ground && rollWait == 0 && amaguri.karakuri.Realms.ours(mc.level)
			&& !p.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)) {
			rollDir = inputDirection(p);
			rollLeft = MoveMath.ROLL_TICKS;
			rollWait = MoveMath.ROLL_COOLDOWN;
			slideLeft = 0;
			send(6);
		}

		if (ground && shiftPressed && p.isSprinting() && slideLeft == 0
			&& !p.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)) {
			slideDir = direction(p);
			slideLeft = MoveMath.slideTicks(Loadout.stat(p, Stat.SLIDE_DISTANCE));
			send(0);
		}

		if (jumpPressed) {
			if (ground) {
				if (slideLeft > 0) {
					double mult = Loadout.stat(p, Stat.JUMP_HEIGHT);
					bigVelocity = slideDir.scale(MoveMath.bigJumpSpeed(mult));
					bigJump = true;
					slideLeft = 0;
					p.setDeltaMovement(bigVelocity.x, MoveMath.bigJumpVelocity(mult), bigVelocity.z);
					send(1);
				}
			} else {
				airHold = 0;
				Vec3 away = awayFromWall(p);
				if (away != null && wallKicks < MoveMath.MAX_WALL_KICKS) {
					wallKicks++;
					stopGlide();
					bigJump = false;
					p.setDeltaMovement(away.x * MoveMath.WALL_KICK_PUSH,
						MoveMath.velocityForHeight(MoveMath.DOUBLE_JUMP_HEIGHT), away.z * MoveMath.WALL_KICK_PUSH);
					send(3);
				} else if (!doubleUsed) {
					doubleUsed = true;
					stopGlide();
					Vec3 v = p.getDeltaMovement();
					p.setDeltaMovement(v.x, MoveMath.velocityForHeight(MoveMath.DOUBLE_JUMP_HEIGHT), v.z);
					send(2);
				}
			}
		}

		if (rollLeft > 0) {
			if (slideLeft > 0 || !ground) {
				rollLeft = 0;
			} else {
				rollLeft--;
				Vec3 input = inputAcceleration(p, shift);
				// 転がる時間はそのままで、歯車の分だけ速く遠くへ
				double speed = MoveMath.ROLL_SPEED * Loadout.stat(p, Stat.ROLL_DISTANCE);
				p.setDeltaMovement(rollDir.x * speed - input.x, p.getDeltaMovement().y, rollDir.z * speed - input.z);
			}
		}

		if (slideLeft > 0) {
			if (!ground || p.horizontalCollision) {
				slideLeft = 0;
			} else {
				slideLeft--;
				Vec3 input = inputAcceleration(p, shift);
				p.setDeltaMovement(slideDir.x * MoveMath.SLIDE_SPEED - input.x, p.getDeltaMovement().y,
					slideDir.z * MoveMath.SLIDE_SPEED - input.z);
			}
		}

		tickHang(mc, p, ground);
		if (!hanging) tickGlide(p, ground, jump);

		if (bigJump && !ground) {
			if (p.horizontalCollision) bigJump = false;
			else p.setDeltaMovement(bigVelocity.x, p.getDeltaMovement().y, bigVelocity.z);
		}
	}

	/** 糸吊り: 空中で武器を構えている間、操り糸に吊られてゆっくり落ちる。 */
	private static void tickHang(Minecraft mc, LocalPlayer p, boolean ground) {
		// 昇降台と噴き上げの通り道では吊らない（台から浮いて残されるため）
		if (mc.level.getBlockState(p.blockPosition()).is(amaguri.karakuri.mission.MansionBlocks.DRAFT)) ground = true;
		boolean want = !ground && airTicks > 2 && mc.options.keyUse.isDown() && hangUsed < MoveMath.HANG_TICKS
			&& amaguri.karakuri.Realms.ours(mc.level) && amaguri.karakuri.weapon.WeaponInit.of(p.getMainHandItem()) != null;
		if (!want) {
			stopHang();
			return;
		}
		if (!hanging) {
			hanging = true;
			stopGlide();
			bigJump = false;
			send(7);
		}
		hangUsed++;
		Vec3 v = p.getDeltaMovement();
		p.setDeltaMovement(v.x * MoveMath.HANG_DRAG, v.y > 0 ? v.y * 0.75 : Math.max(v.y, -MoveMath.HANG_FALL), v.z * MoveMath.HANG_DRAG);
	}

	/** 入力している向き（入力が無ければ視線の向き）。 */
	private static Vec3 inputDirection(LocalPlayer p) {
		Vec3 a = inputAcceleration(p, false);
		if (a.lengthSqr() > 1.0e-8) return a.normalize();
		double yaw = Math.toRadians(p.getYRot());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}

	private static void tickGlide(LocalPlayer p, boolean ground, boolean jump) {
		if (!jump || ground) {
			airHold = -1;
			stopGlide();
			return;
		}
		if (airHold < 0) return;
		airHold++;
		int max = MoveMath.glideTicks(Loadout.stat(p, Stat.GLIDE_TIME));
		Vec3 v = p.getDeltaMovement();
		if (airHold < MoveMath.GLIDE_HOLD_TICKS || v.y >= 0) return;
		if (glideUsed >= max) {
			stopGlide();
			return;
		}
		if (!gliding) {
			gliding = true;
			bigJump = false;
			send(4);
		}
		glideUsed++;
		p.setDeltaMovement(v.x, Math.max(v.y, -MoveMath.GLIDE_FALL), v.z);
	}

	/** 進んでいる向き（止まりかけなら視線の向き）。 */
	private static Vec3 direction(LocalPlayer p) {
		Vec3 v = p.getDeltaMovement();
		Vec3 h = new Vec3(v.x, 0, v.z);
		if (h.lengthSqr() > 0.01) return h.normalize();
		double yaw = Math.toRadians(p.getYRot());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}

	/** この tick にキー入力で足される地上の加速。スライディングの速さを保つために引く。 */
	private static Vec3 inputAcceleration(LocalPlayer p, boolean shift) {
		Vec2 move = p.input.getMoveVector();
		double x = move.x;
		double z = move.y;
		double len = Math.sqrt(x * x + z * z);
		if (len < 1.0e-4) return Vec3.ZERO;
		double a = p.getSpeed() * 0.98 * (shift ? 0.3 : 1.0) / Math.max(1.0, len);
		double yaw = Math.toRadians(p.getYRot());
		double sin = Math.sin(yaw);
		double cos = Math.cos(yaw);
		return new Vec3((x * cos - z * sin) * a, 0, (z * cos + x * sin) * a);
	}

	/** 触れている壁から離れる向き。壁が無ければ null。 */
	private static Vec3 awayFromWall(LocalPlayer p) {
		double x = 0;
		double z = 0;
		boolean touching = false;
		int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] s : sides) {
			if (!p.level().noCollision(p, p.getBoundingBox().deflate(0, 0.1, 0).move(s[0] * 0.15, 0, s[1] * 0.15))) {
				touching = true;
				x -= s[0];
				z -= s[1];
			}
		}
		if (!touching) return null;
		Vec3 away = new Vec3(x, 0, z);
		// 両側が壁（狭い通路）なら視線の向きへ
		if (away.lengthSqr() < 0.01) return direction(p);
		return away.normalize();
	}
}
