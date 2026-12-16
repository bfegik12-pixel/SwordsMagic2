package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Песка: Песчаный залп, Песчаная буря, Зыбучие пески. */
public class SandSwordItem extends ElementalSwordItem {
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    public SandSwordItem(Properties properties) {
        super(properties, 0xE3C078, 80, 260, 220);
    }

    private static final int COLOR = 0xE3C078;

    private static BlockParticleOption sandDust() {
        return new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
    }

    private static void blind(LivingEntity e, int ticks) {
        e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0));
    }

    // ------------------------------------------------------------------ 1. Песчаный залп

    /** Песчаный залп: веер летящих песчаных глыб слепит, замедляет и отбрасывает врагов. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 feet = player.position();
        final Vec3 origin = player.getEyePosition().subtract(0.0, 0.35, 0.0);
        final Set<LivingEntity> hit = new HashSet<>();

        Fx.sound(level, feet, SoundEvents.SAND_BREAK, 1.5F, 0.6F);
        Fx.sound(level, feet, SoundEvents.GRAVEL_BREAK, 1.2F, 0.7F);
        Fx.sound(level, feet, SoundEvents.ENDER_DRAGON_FLAP, 1.0F, 1.3F);
        Fx.screenFx(level, feet, 16.0, 0.8F, 8, Fx.argb(50, 230, 200, 120), 6);

        // 3D: семь песчаных глыб веером (песок чередуется с жёлтым стеклом, чтобы поток был "дымным")
        for (int k = -3; k <= 3; k++) {
            Vec3 dir = flat.yRot((float) (k * 0.22));
            Vec3 start = feet.add(dir.scale(1.6)).add(0.0, 1.0, 0.0);
            Vec3 end = feet.add(dir.scale(11.0)).add(0.0, 1.4, 0.0);
            boolean solid = (k & 1) == 0;
            Visual chunk = Visual.block(level, solid ? Blocks.SAND : Blocks.YELLOW_STAINED_GLASS, start,
                    new Vector3f(1.0F, 1.0F, 1.0F), new Quaternionf());
            chunk.animateTo(end, new Vector3f(2.6F, 2.2F, 2.6F), Visual.spin(solid ? 120.0F : -120.0F, 0.4F, 1.0F, 0.3F), 9);
            chunk.removeAfter(14);
        }
        // 3D: песчаные росчерки, два ряда песчаных столбов и волна-кольцо
        for (int k = 0; k < 3; k++) {
            final int kk = k;
            TaskScheduler.schedule(1 + k * 2, () -> Arcane.slash(level,
                    feet.add(flat.scale(1.6)).add(0.0, 0.9 + kk * 0.5, 0.0), flat, 10.0F, 5.0F + kk * 1.5F, 90.0F,
                    kk == 1 ? Arcane.light(COLOR) : COLOR));
        }
        for (int row = 0; row < 2; row++) {
            final int delay = 2 + row * 3;
            final double dist = 4.0 + row * 4.0;
            for (int k = -1; k <= 1; k++) {
                final Vec3 pos = Arcane.ground(level, feet.add(flat.yRot((float) (k * 0.3)).scale(dist)));
                TaskScheduler.schedule(delay, () -> Arcane.pillar(level, pos, 3.0F, 1.6F, COLOR, 12));
            }
        }
        Arcane.impact(level, feet, 5.0F, COLOR);
        Arcane.ring(level, feet, 2.0F, 18.0F, COLOR, 8);

        TaskScheduler.repeat(9, 1, i -> {
            if (!player.isAlive()) {
                return;
            }
            double dist = 1.2 + i * 1.0;
            for (int k = -6; k <= 6; k++) {
                Vec3 dir = look.yRot((float) (k * 0.1));
                Vec3 p = origin.add(dir.scale(dist));
                level.sendParticles(sandDust(), p.x, p.y, p.z, Fx.n(4), 0.15, 0.15, 0.15, 0.05);
                if (k % 3 == 0) {
                    level.sendParticles(ParticleTypes.POOF, p.x, p.y, p.z, Fx.n(1), 0.1, 0.1, 0.1, 0.02);
                }
            }
            Vec3 center = origin.add(look.scale(dist));
            double radius = 1.3 + dist * 0.3;
            for (LivingEntity e : Fx.enemiesAround(level, player, center, radius)) {
                if (hit.add(e)) {
                    Fx.hit(player, e, 7.0F);
                    blind(e, 80);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                    Fx.launch(e, look.scale(0.9).add(0.0, 0.3, 0.0));
                    Fx.particles(level, sandDust(), e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 30, 0.4, 0.1);
                    Fx.sound(level, e.position(), SoundEvents.SAND_BREAK, 1.0F, 0.9F);
                }
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ 2. Песчаная буря

    /** Песчаная буря: 4 секунды вокруг тебя кружит буря из плит и песчинок, слепя и замедляя врагов. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final int duration = 80;
        final int grainCount = 12;
        final double radius = 7.0;
        Vec3 start = player.position();

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1));
        Fx.sound(level, start, SoundEvents.ENDER_DRAGON_FLAP, 1.3F, 0.6F);
        Fx.sound(level, start, SoundEvents.SAND_BREAK, 1.5F, 0.5F);
        Fx.screenFx(level, start, 16.0, 1.0F, 10, Fx.argb(70, 235, 200, 110), 8);

        // 3D: вихрь, печать под ногами и небесная печать следуют за игроком
        final List<Visual> follow = new ArrayList<>();
        follow.addAll(Arcane.vortex(level, start, 7.5F, 5.2F, COLOR, duration));
        follow.addAll(Arcane.skySeal(level, start, 8.0F, 5.0F, COLOR, duration));
        final List<Visual> seal = Arcane.groundSeal(level, start, 6.2F, COLOR, Arcane.GLYPH_SAND, Arcane.STAR, duration);
        // 3D: песчинки-кубики летают по спирали
        final Visual[] grains = new Visual[grainCount];
        for (int g = 0; g < grainCount; g++) {
            grains[g] = Visual.cube(level, g % 3 == 0 ? Blocks.SANDSTONE : Blocks.SAND, start.add(0.0, 1.0, 0.0), 0.5F);
        }

        TaskScheduler.repeat(duration, 1, i -> {
            if (i == duration - 1) {
                for (Visual v : grains) {
                    v.shrinkAndRemove(4);
                }
                Arcane.impact(level, player.position(), 7.0F, COLOR);
            }
            if (!player.isAlive() || player.level() != level) {
                return;
            }
            Vec3 c = player.position();
            for (Visual v : follow) {
                v.setAnchor(c);
            }
            for (Visual v : seal) {
                v.setAnchor(c.add(0.0, 0.05, 0.0));
            }
            for (Visual v : grains) {
                v.setAnchor(c);
            }
            if (i % 2 == 0 && i < duration - 4) {
                for (int g = 0; g < grainCount; g++) {
                    double theta = i * 0.5 + g * (Math.PI * 2.0 / grainCount);
                    double rad = 2.0 + (g % 4) * 1.2;
                    double y = 0.4 + ((g * 7 + i / 2) % 12) * 0.35;
                    grains[g].animate(new Vec3(Math.cos(theta) * rad, y, Math.sin(theta) * rad),
                            new Vector3f(0.5F, 0.5F, 0.5F), Visual.spin(i * 30.0F + g * 25.0F, 1.0F, 0.5F, 0.2F), 2);
                }
            }

            level.sendParticles(sandDust(), c.x, c.y + 1.5, c.z, Fx.n(14), radius * 0.5, 1.0, radius * 0.5, 0.05);
            if (i % 15 == 0) {
                Fx.sound(level, c, SoundEvents.SAND_BREAK, 1.0F, 0.6F);
                Fx.sound(level, c, SoundEvents.ENDER_DRAGON_FLAP, 0.9F, 0.7F);
            }
            if (i % 20 == 0) {
                Fx.screenFx(level, c, 14.0, 0.7F, 8, Fx.argb(45, 235, 200, 110), 8);
            }
            if (i % 10 == 2) {
                Arcane.ring(level, c, 2.0F, (float) (radius * 2.0), COLOR, 7);
                for (LivingEntity e : Fx.enemiesAround(level, player, c.add(0.0, 1.0, 0.0), radius)) {
                    Fx.magic(player, e, 3.0F);
                    blind(e, 60);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                    Vec3 away = e.position().subtract(c);
                    away = new Vec3(away.x, 0.0, away.z).normalize();
                    Fx.launch(e, away.scale(0.35).add(0.0, 0.3, 0.0));
                }
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ 3. Зыбучие пески

    /** Зыбучие пески: воронка в точке прицела стягивает врагов 5 секунд, затем взрывается песчаными шипами. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final Vec3 target = Fx.rayTarget(player, 24.0);
        final double radius = 4.5;
        final int duration = 100;

        Fx.sound(level, target, SoundEvents.SAND_BREAK, 1.5F, 0.5F);
        Fx.sound(level, target, SoundEvents.SAND_PLACE, 1.5F, 0.6F);
        Fx.screenFx(level, target, 28.0, 0.8F, 10, 0, 0);

        // 3D: печать-воронка на земле и звёздные следы в небе над ней
        Arcane.groundSeal(level, target, 5.4F, COLOR, Arcane.GLYPH_SAND, Arcane.WEB, duration + 4);
        Arcane.skySeal(level, target, 7.0F, 4.5F, COLOR, duration + 4);
        Arcane.pillar(level, target, 9.0F, 2.4F, COLOR, duration);

        TaskScheduler.repeat(duration, 1, i -> {
            if (i % 25 == 0) {
                Arcane.ring(level, target, (float) (radius * 2.4), 1.5F, COLOR, 12); // кольцо сжимается к центру
            }
            if (i % 2 == 0) {
                double a = i * 0.7;
                for (int arm = 0; arm < 3; arm++) {
                    double aa = a + arm * (Math.PI * 2.0 / 3.0);
                    for (int s = 0; s < 4; s++) {
                        double r = radius - s * 1.0;
                        level.sendParticles(sandDust(),
                                target.x + Math.cos(aa + s * 0.6) * r, target.y + 0.3,
                                target.z + Math.sin(aa + s * 0.6) * r, Fx.n(2), 0.1, 0.1, 0.1, 0.02);
                    }
                }
            }
            if (i % 20 == 0) {
                Fx.sound(level, target, SoundEvents.SAND_STEP, 1.5F, 0.5F);
            }

            // стягиваем и держим врагов
            for (LivingEntity e : Fx.enemiesAround(level, player, target, radius)) {
                Vec3 to = target.subtract(e.position());
                to = new Vec3(to.x, 0.0, to.z);
                if (to.lengthSqr() > 0.6) {
                    Vec3 pull = to.normalize().scale(0.1);
                    Vec3 motion = e.getDeltaMovement();
                    Fx.launch(e, new Vec3(motion.x * 0.6 + pull.x, motion.y, motion.z * 0.6 + pull.z));
                }
                if (i % 10 == 0) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3));
                }
                if (i % 20 == 10) {
                    Fx.magic(player, e, 2.0F);
                }
            }

            if (i == duration - 1) {
                spikeBurst(level, player, target, radius);
            }
        });
        return true;
    }

    private static void spikeBurst(ServerLevel level, Player player, Vec3 target, double radius) {
        Fx.sound(level, target, SoundEvents.GENERIC_EXPLODE, 1.3F, 1.3F);
        Fx.sound(level, target, SoundEvents.SAND_BREAK, 2.0F, 0.5F);
        Fx.screenFx(level, target, 32.0, 2.0F, 14, Fx.argb(90, 235, 200, 110), 8);
        Fx.particles(level, sandDust(), target.add(0.0, 1.0, 0.0), 80, 2.0, 0.2);

        // 3D: вспышка, столб света, вихрь и песчаные кристаллы-шипы вырастают из земли
        Arcane.impact(level, target, 11.0F, COLOR);
        Arcane.pillar(level, target, 14.0F, 4.2F, COLOR, 14);
        Arcane.vortex(level, target, 6.0F, 4.8F, COLOR, 20);
        Arcane.crystalBurst(level, target, 11, 0.5F, (float) (radius * 0.95), 2.2F, 4.2F, COLOR, 30);
        Arcane.ring(level, target, 2.0F, (float) (radius * 2.6), Arcane.light(COLOR), 8);

        for (LivingEntity e : Fx.enemiesAround(level, player, target, radius)) {
            Fx.magic(player, e, 8.0F);
            blind(e, 60);
            Fx.launch(e, new Vec3(0.0, 0.9, 0.0));
        }
    }

    // ------------------------------------------------------------------ пассивки

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_SAND;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return sandDust();
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.POOF;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        blind(target, 40);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0));
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, sandDust(), c, 25, 0.4, 0.1);
        Fx.particles(level, ParticleTypes.POOF, c, 5, 0.3, 0.02);
        Fx.sound(level, c, SoundEvents.SAND_BREAK, 0.8F, 1.0F);
        Fx.sound(level, c, SoundEvents.SAND_HIT, 0.8F, 1.2F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(sandDust(), h.x, h.y, h.z, Fx.n(3), 0.15, 0.2, 0.15, 0.02);
        if (level.random.nextInt(4) == 0) {
            level.sendParticles(ParticleTypes.POOF, h.x, h.y, h.z, Fx.n(1), 0.1, 0.1, 0.1, 0.01);
        }
    }

    /** В руке: Спешка (ускоренная добыча). */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60, 0, true, false, true));
    }
}
