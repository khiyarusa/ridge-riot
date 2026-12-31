//! Ridge Riot native simulation core (Rust).
//!
//! Owns the per-step vehicle dynamics: spring/damper suspension, tyre slip and
//! drivetrain, rigid body rotation, terrain contact, jump/landing physics, crash
//! detection, fuel burn and pickup geometry. The Kotlin simulation in `game/`
//! mirrors the same equations and is used as the JVM/test fallback; Android loads
//! this library through `NativeCore` (JNI wrapper in `jni/jni_bridge.c`).
//!
//! All functions are deterministic, allocation-free and operate on a fixed float
//! state array so the JNI bridge never allocates in the 120 Hz hot loop.

use std::f32::consts::PI;

const KIND_RAMP: i32 = 0;
const KIND_HILL: i32 = 1;
const KIND_WHOOPS: i32 = 2;
const KIND_VALLEY: i32 = 3;
const KIND_BRIDGE: i32 = 4;
const KIND_ICE: i32 = 5;
const KIND_WATER: i32 = 6;
const KIND_MUD: i32 = 7;
const TWO_PI: f32 = 6.2831855;
const ONE_PI: f32 = 3.1415927;

const GRAVITY: f32 = 9.81;
const WHEEL_RADIUS: f32 = 0.33;
const WHEEL_Y: f32 = 0.37;
const BODY_HALF_WIDTH: f32 = 1.02;
const BODY_TOP: f32 = -0.44;
const BODY_BOTTOM: f32 = 0.34;
const ENGINE_TORQUE: f32 = 360.0;
const WHEEL_INERTIA: f32 = 1.15;
const BRAKE_TORQUE: f32 = 820.0;
const ENGINE_BRAKE_TORQUE: f32 = 22.0;
const TIRE_STIFFNESS: f32 = 9000.0;
const TRACTION: f32 = 1.32;
const ROLLING_TORQUE: f32 = 5.0;
const SUSPENSION_K: f32 = 34000.0;
const SUSPENSION_C: f32 = 2100.0;
const BUMP_STOP_K: f32 = 130000.0;
const BUMP_STOP_TRAVEL: f32 = 0.085;
const MAX_NORMAL_FORCE: f32 = 30000.0;
const BODY_K: f32 = 70000.0;
const BODY_C: f32 = 4600.0;
const AIR_REACTION: f32 = 0.04;
const AIR_DAMPING: f32 = 0.20;
const AIR_PITCH_GAS: f32 = 5.2;
const AIR_PITCH_BRAKE: f32 = 5.0;
const LANDING_CRASH_ANGLE: f32 = 1.05;
const LANDING_CRASH_SPEED: f32 = 6.5;
const DRAG: f32 = 1.15;
const MAX_ANGULAR_VELOCITY: f32 = 9.0;
const MAX_SPEED: f32 = 33.0;
const SHIFT_CUT: f32 = 0.16;
const SLOPE_DELTA: f32 = 0.12;
const IDLE_RPM: f32 = 900.0;
const REDLINE_RPM: f32 = 6800.0;
const UPSHIFT_RPM: f32 = 6250.0;
const DOWNSHIFT_RPM: f32 = 1550.0;
const FINAL_DRIVE: f32 = 3.90;

const BODY_POINTS: [f32; 12] = [
    -BODY_HALF_WIDTH, BODY_TOP,
    BODY_HALF_WIDTH, BODY_TOP,
    -BODY_HALF_WIDTH, BODY_BOTTOM,
    BODY_HALF_WIDTH, BODY_BOTTOM,
    1.04, -0.04,
    -1.04, -0.04,
];
const ROOF_POINTS: [f32; 2] = [-BODY_HALF_WIDTH, BODY_HALF_WIDTH];
const GEAR_RATIOS: [f32; 7] = [3.55, 2.30, 1.70, 1.30, 1.05, 0.86, 0.72];

struct Feature { start: f32, end: f32, height: f32, kind: i32, bumps: i32 }

const MEADOW: [Feature; 15] = [
    Feature { start: 46.0, end: 62.0, height: 0.55, kind: KIND_BRIDGE, bumps: 0 },
    Feature { start: 95.0, end: 114.0, height: 2.4, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 150.0, end: 186.0, height: 0.5, kind: KIND_WHOOPS, bumps: 9 },
    Feature { start: 230.0, end: 268.0, height: 7.0, kind: KIND_HILL, bumps: 0 },
    Feature { start: 276.0, end: 300.0, height: -0.35, kind: KIND_WATER, bumps: 0 },
    Feature { start: 310.0, end: 326.0, height: 0.9, kind: KIND_WHOOPS, bumps: 5 },
    Feature { start: 336.0, end: 358.0, height: -0.3, kind: KIND_MUD, bumps: 0 },
    Feature { start: 370.0, end: 396.0, height: 3.6, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 410.0, end: 438.0, height: -4.2, kind: KIND_VALLEY, bumps: 0 },
    Feature { start: 480.0, end: 522.0, height: 7.6, kind: KIND_HILL, bumps: 0 },
    Feature { start: 600.0, end: 632.0, height: 0.65, kind: KIND_WHOOPS, bumps: 6 },
    Feature { start: 700.0, end: 728.0, height: 3.2, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 800.0, end: 840.0, height: 6.8, kind: KIND_HILL, bumps: 0 },
    Feature { start: 930.0, end: 950.0, height: 1.05, kind: KIND_WHOOPS, bumps: 5 },
    Feature { start: 1030.0, end: 1062.0, height: 3.0, kind: KIND_RAMP, bumps: 0 },
];
const DESERT: [Feature; 15] = [
    Feature { start: 50.0, end: 66.0, height: 0.55, kind: KIND_BRIDGE, bumps: 0 },
    Feature { start: 88.0, end: 108.0, height: 3.2, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 140.0, end: 200.0, height: 0.55, kind: KIND_WHOOPS, bumps: 8 },
    Feature { start: 235.0, end: 300.0, height: 6.4, kind: KIND_HILL, bumps: 0 },
    Feature { start: 306.0, end: 332.0, height: -0.35, kind: KIND_WATER, bumps: 0 },
    Feature { start: 340.0, end: 372.0, height: 4.4, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 378.0, end: 396.0, height: -0.3, kind: KIND_MUD, bumps: 0 },
    Feature { start: 400.0, end: 448.0, height: -3.2, kind: KIND_VALLEY, bumps: 0 },
    Feature { start: 490.0, end: 545.0, height: 8.2, kind: KIND_HILL, bumps: 0 },
    Feature { start: 590.0, end: 620.0, height: 5.0, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 650.0, end: 680.0, height: 0.8, kind: KIND_WHOOPS, bumps: 4 },
    Feature { start: 720.0, end: 790.0, height: 7.4, kind: KIND_HILL, bumps: 0 },
    Feature { start: 840.0, end: 872.0, height: 3.4, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 930.0, end: 990.0, height: 6.2, kind: KIND_HILL, bumps: 0 },
    Feature { start: 1040.0, end: 1090.0, height: 5.2, kind: KIND_RAMP, bumps: 0 },
];
const SNOW: [Feature; 17] = [
    Feature { start: 48.0, end: 64.0, height: 0.55, kind: KIND_BRIDGE, bumps: 0 },
    Feature { start: 90.0, end: 118.0, height: 2.0, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 135.0, end: 175.0, height: 0.6, kind: KIND_WHOOPS, bumps: 7 },
    Feature { start: 182.0, end: 206.0, height: -0.12, kind: KIND_ICE, bumps: 0 },
    Feature { start: 210.0, end: 280.0, height: 8.0, kind: KIND_HILL, bumps: 0 },
    Feature { start: 300.0, end: 330.0, height: 0.75, kind: KIND_WHOOPS, bumps: 5 },
    Feature { start: 334.0, end: 354.0, height: -0.35, kind: KIND_WATER, bumps: 0 },
    Feature { start: 360.0, end: 410.0, height: -5.5, kind: KIND_VALLEY, bumps: 0 },
    Feature { start: 440.0, end: 530.0, height: 9.0, kind: KIND_HILL, bumps: 0 },
    Feature { start: 560.0, end: 590.0, height: 0.9, kind: KIND_WHOOPS, bumps: 4 },
    Feature { start: 620.0, end: 660.0, height: 4.2, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 664.0, end: 696.0, height: -0.3, kind: KIND_MUD, bumps: 0 },
    Feature { start: 700.0, end: 760.0, height: -4.8, kind: KIND_VALLEY, bumps: 0 },
    Feature { start: 800.0, end: 900.0, height: 9.6, kind: KIND_HILL, bumps: 0 },
    Feature { start: 950.0, end: 975.0, height: 0.9, kind: KIND_WHOOPS, bumps: 4 },
    Feature { start: 1000.0, end: 1045.0, height: 4.8, kind: KIND_RAMP, bumps: 0 },
    Feature { start: 1080.0, end: 1140.0, height: 7.5, kind: KIND_HILL, bumps: 0 },
];

pub struct Terrain { pub seed: i32, pub biome: i32, feats: &'static [Feature], noise_scale: f32, wavelength: f32, course_end: f32 }

impl Terrain {
    pub fn new(seed: i32, biome: i32) -> Self {
        let b = biome.clamp(0, 2);
        let feats: &'static [Feature] = match b { 0 => &MEADOW, 1 => &DESERT, _ => &SNOW };
        let mut end = 0.0f32;
        for f in feats.iter() { if f.end > end { end = f.end; } }
        let (noise_scale, wavelength) = match b { 0 => (1.0, 34.0), 1 => (1.25, 46.0), _ => (1.35, 29.0) };
        Terrain { seed, biome: b, feats, noise_scale, wavelength, course_end: end + 16.0 }
    }

    #[inline(always)]
    fn hash(&self, value: i32) -> f32 {
        let mut h = value.wrapping_mul(374761393).wrapping_add(self.seed.wrapping_mul(668265263));
        h = (h ^ ((h as u32) >> 13) as i32).wrapping_mul(1274126177);
        h ^= ((h as u32) >> 16) as i32;
        (((h & 0x7FFFFFFF) as f32) / 1073741823.5) - 1.0
    }

    #[inline(always)]
    fn noise(&self, x: f32, wavelength: f32) -> f32 {
        let scaled = x / wavelength;
        let cell = scaled.floor() as i32;
        let t = scaled - cell as f32;
        let smooth = t * t * (3.0 - 2.0 * t);
        let a = self.hash(cell);
        let b = self.hash(cell + 1);
        a + (b - a) * smooth
    }

    #[inline(always)]
    pub fn elevation_at(&self, x: f32) -> f32 {
        let blend = smooth_step(8.0, 30.0, x);
        let mut elevation = blend * self.noise_scale * (
            1.85 * self.noise(x, self.wavelength) +
                0.85 * self.noise(x + 17.3, 13.0) +
                0.32 * self.noise(x + 91.7, 4.6)
        );
        for f in self.feats.iter() { elevation += feature_elevation(f, x); }
        if x > self.course_end {
            let t = (x - self.course_end) / 150.0;
            elevation += 2.0 * t.sin() * (0.4 + 0.6 * smooth_step(0.0, 2.0, t));
        }
        elevation
    }

    #[inline(always)]
    pub fn surface_y(&self, x: f32) -> f32 { -self.elevation_at(x) }

    #[inline(always)]
    pub fn slope_at(&self, x: f32) -> f32 {
        (self.surface_y(x + SLOPE_DELTA) - self.surface_y(x - SLOPE_DELTA)) / (2.0 * SLOPE_DELTA)
    }

    #[inline(always)]
    fn surface_kind_at(&self, x: f32) -> i32 {
        for f in self.feats.iter() {
            if x > f.start && x < f.end {
                return match f.kind {
                    KIND_BRIDGE => 1,
                    KIND_ICE => 5,
                    KIND_WATER => 6,
                    KIND_MUD => 7,
                    _ => self.base_ground_kind(x),
                };
            }
        }
        self.base_ground_kind(x)
    }

    #[inline(always)]
    fn base_ground_kind(&self, x: f32) -> i32 {
        // Flat start pad is hard-packed ground. Further out the surface varies with
        // the biome and deterministic patches: grass/dirt in meadow, sand/rock in
        // desert, packed snow/rock in the snow course.
        if x < 30.0 { return 0; }
        let patch = ((x * 0.021).floor() as i32) & 3;
        match self.biome {
            0 => if patch == 0 { 3 } else { 2 },
            1 => if patch == 0 || patch == 2 { 4 } else { 8 },
            _ => if patch == 1 { 4 } else { 0 },
        }
    }
}

#[inline(always)]
fn smooth_step01(t: f32) -> f32 {
    let c = t.clamp(0.0, 1.0);
    c * c * (3.0 - 2.0 * c)
}
#[inline(always)]
fn smooth_step(edge0: f32, edge1: f32, x: f32) -> f32 {
    smooth_step01(((x - edge0) / (edge1 - edge0)).clamp(0.0, 1.0))
}
#[inline(always)]
fn feature_elevation(f: &Feature, x: f32) -> f32 {
    if x <= f.start || x >= f.end { return 0.0; }
    let t = (x - f.start) / (f.end - f.start);
    match f.kind {
        KIND_RAMP => if t < 0.74 { f.height * smooth_step01(t / 0.74) } else { f.height * (1.0 - smooth_step01((t - 0.74) / 0.26)) },
        KIND_HILL => f.height * 0.5 * (1.0 - (TWO_PI * t).cos()),
        KIND_WHOOPS => f.height * (TWO_PI * f.bumps as f32 * t).sin() * (ONE_PI * t).sin(),
        KIND_VALLEY | KIND_WATER | KIND_MUD => { let s = (ONE_PI * t).sin(); f.height * s * s }
        KIND_BRIDGE | KIND_ICE => f.height * (ONE_PI * t).sin(),
        _ => 0.0,
    }
}

fn rpm_for_wheel_omega(wheel_omega: f32, gear: i32) -> f32 {
    let ratio = GEAR_RATIOS[gear.clamp(0, 6) as usize];
    let rpm = wheel_omega.abs() / (2.0 * PI) * ratio * FINAL_DRIVE * 60.0;
    rpm.clamp(0.0, REDLINE_RPM * 1.08)
}
fn gear_factor(gear: i32) -> f32 {
    let ratio = GEAR_RATIOS[gear.clamp(0, 6) as usize];
    0.45 + 0.55 * (ratio / GEAR_RATIOS[0])
}
fn torque_factor(rpm: f32) -> f32 {
    // Realistic naturally-aspirated curve: peak torque around 55% of the rev range,
    // falling away toward the limiter. Values are normalized to 1.0 at peak.
    let t = ((rpm - IDLE_RPM) / (REDLINE_RPM - IDLE_RPM)).clamp(0.0, 1.2);
    (0.58 + 1.52 * t - 1.38 * t * t).clamp(0.42, 1.0)
}
fn sign(x: f32) -> f32 { if x > 0.0 { 1.0 } else if x < 0.0 { -1.0 } else { 0.0 } }

fn tire_factor(tire: i32, surface: i32) -> f32 {
    match tire {
        1 => match surface { 0 | 1 | 4 => 1.05, 2 => 1.02, 3 => 0.92, 5 => 0.72, 6 | 7 => 0.88, 8 => 0.84, _ => 1.0 },
        2 => match surface { 6 | 7 | 8 => 1.15, 2 => 1.08, 3 => 1.06, 5 => 0.95, 1 | 4 => 0.94, 0 => 1.0, _ => 1.0 },
        _ => 1.0,
    }
}
fn surface_grip(kind: i32) -> f32 {
    // 0 ground/pavement, 1 bridge, 2 grass, 3 dirt, 4 rock, 5 ice, 6 water, 7 mud, 8 sand
    match kind { 2 => 0.94, 3 => 0.86, 4 => 1.04, 5 => 0.72, 6 => 0.88, 7 => 0.82, 8 => 0.78, _ => 1.0 }
}

/// State layout shared with Kotlin `NativeCore`.
pub const S_X: usize = 0;
pub const S_Y: usize = 1;
pub const S_ANGLE: usize = 2;
pub const S_VX: usize = 3;
pub const S_VY: usize = 4;
pub const S_AV: usize = 5;
pub const S_WSR: usize = 6;
pub const S_WSF: usize = 7;
pub const S_WOR: usize = 8;
pub const S_WOF: usize = 9;
pub const S_THROTTLE: usize = 10;
pub const S_BRAKE: usize = 11;
pub const S_GEAR: usize = 12;
pub const S_RPM: usize = 13;
pub const S_SHIFT: usize = 14;
pub const S_SHIFTING: usize = 15;
pub const S_REAR_SLIP: usize = 16;
pub const S_FRONT_SLIP: usize = 17;
pub const S_REAR_COMP: usize = 18;
pub const S_FRONT_COMP: usize = 19;
pub const S_REAR_GROUND: usize = 20;
pub const S_FRONT_GROUND: usize = 21;
pub const S_CRASHED: usize = 22;
pub const S_CRASH_CAUSE: usize = 23;
pub const S_AIR_TIME: usize = 24;
pub const S_FLIP_TIME: usize = 25;
pub const S_SAFE_X: usize = 26;
pub const S_REAR_LOAD: usize = 27;
pub const S_FRONT_LOAD: usize = 28;
pub const S_LONG_ACCEL: usize = 29;
pub const S_AIR_ROT: usize = 30;
pub const S_LAND_IMPACT: usize = 31;
pub const S_ROLL: usize = 32;
pub const STATE_LEN: usize = 40;

pub struct Params {
    pub seed: i32,
    pub biome: i32,
    pub biome_grip: f32,
    pub engine_scale: f32,
    pub grip_scale: f32,
    pub suspension_scale: f32,
    pub mass: f32,
    pub inertia: f32,
    pub front_axle: f32,
    pub rear_axle: f32,
    pub front_share: f32,
    pub drag_scale: f32,
    pub tire_type: i32,
}

#[inline(always)]
fn read_state(s: &[f32]) -> [f32; STATE_LEN] {
    let mut out = [0.0f32; STATE_LEN];
    for i in 0..STATE_LEN { out[i] = s[i]; }
    out
}

pub fn car_step(s: &mut [f32], p: &Params, dt: f32, gas_input: f32, brake_input: f32) {
    let terrain = Terrain::new(p.seed, p.biome);
    let mut st = read_state(s);
    let mut x = st[S_X]; let mut y = st[S_Y]; let mut angle = st[S_ANGLE];
    let mut vx = st[S_VX]; let mut vy = st[S_VY]; let mut angular_velocity = st[S_AV];
    let mut wheel_spin_rear = st[S_WSR]; let mut wheel_spin_front = st[S_WSF];
    let mut wheel_omega_rear = st[S_WOR]; let mut wheel_omega_front = st[S_WOF];
    let mut gear = st[S_GEAR] as i32; let mut rpm = st[S_RPM];
    let mut shift_timer = st[S_SHIFT];
    let mut rear_slip_speed = st[S_REAR_SLIP]; let mut front_slip_speed = st[S_FRONT_SLIP];
    let mut rear_compression = st[S_REAR_COMP]; let mut front_compression = st[S_FRONT_COMP];
    let mut rear_grounded = st[S_REAR_GROUND] > 0.5; let mut front_grounded = st[S_FRONT_GROUND] > 0.5;
    let mut crashed = st[S_CRASHED] > 0.5; let mut crash_cause = st[S_CRASH_CAUSE] as i32;
    let mut airborne_time = st[S_AIR_TIME]; let mut flip_time = st[S_FLIP_TIME];
    let mut safe_x = st[S_SAFE_X];
    let mut air_rotation = st[S_AIR_ROT];
    let mut land_impact = st[S_LAND_IMPACT];

    if !(x.is_finite() && y.is_finite() && vx.is_finite() && vy.is_finite() && angle.is_finite()
        && angular_velocity.is_finite() && wheel_omega_rear.is_finite() && wheel_omega_front.is_finite()) {
        x = safe_x; y = terrain.surface_y(safe_x) - WHEEL_Y - WHEEL_RADIUS;
        angle = 0.0; vx = 0.0; vy = 0.0; angular_velocity = 0.0;
        wheel_omega_rear = 0.0; wheel_omega_front = 0.0; crashed = false; crash_cause = 0;
        rear_grounded = false; front_grounded = false;
        write_state(s, x, y, angle, vx, vy, angular_velocity, wheel_spin_rear, wheel_spin_front,
            wheel_omega_rear, wheel_omega_front, 0.0, 0.0, 0.0, shift_timer, 0.0,
            rear_slip_speed, front_slip_speed, rear_compression, front_compression,
            rear_grounded, front_grounded, crashed, crash_cause as f32, airborne_time, flip_time, safe_x,
            0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        return;
    }
    if dt <= 0.0 { return; }

    let throttle = gas_input.clamp(0.0, 1.0);
    let brake = brake_input.clamp(0.0, 1.0);
    st[S_THROTTLE] = throttle; st[S_BRAKE] = brake;

    let (cos_a, sin_a) = (angle.cos(), angle.sin());
    let mass = p.mass; let inertia = p.inertia;
    let mut force_x = 0.0f32;
    let mut force_y = mass * GRAVITY;
    let mut torque = 0.0f32;
    let mut air_reaction = 0.0f32;
    let mut rear_load = 0.0f32;
    let mut front_load = 0.0f32;
    let was_airborne = !rear_grounded && !front_grounded;
    let prev_vx = vx;

    shift_timer = (shift_timer - dt).max(0.0);
    let mut shifting = shift_timer > 0.0;
    let average_omega = (wheel_omega_rear + wheel_omega_front) * 0.5;
    let target_rpm = rpm_for_wheel_omega(average_omega, gear).clamp(IDLE_RPM, REDLINE_RPM);
    rpm += (target_rpm - rpm) * (1.0 - (-9.0 * dt).exp());
    if !shifting && !(!rear_grounded && !front_grounded) {
        if rpm > UPSHIFT_RPM && gear < 6 {
            gear += 1; shift_timer = SHIFT_CUT; rpm *= 0.72;
        } else if rpm < DOWNSHIFT_RPM && gear > 0 {
            gear -= 1; shift_timer = SHIFT_CUT * 0.55; rpm *= 1.22;
        }
    }
    shifting = shift_timer > 0.0;

    let gf = gear_factor(gear);
    let tf = torque_factor(rpm);
    let engine_torque = if !shifting {
        ENGINE_TORQUE * p.engine_scale * gf * tf * throttle * (1.0 - brake * 0.85)
    } else { 0.0 };
    let engine_braking = if throttle < 0.02 && brake < 0.02 && average_omega.abs() > 0.5 {
        ENGINE_BRAKE_TORQUE * p.engine_scale * gf
    } else { 0.0 };

    for index in 0..2 {
        let is_rear = index == 0;
        let local_x = if is_rear { -p.rear_axle } else { p.front_axle };
        let offset_x = local_x * cos_a - WHEEL_Y * sin_a;
        let offset_y = local_x * sin_a + WHEEL_Y * cos_a;
        let wheel_x = x + offset_x;
        let wheel_y = y + offset_y;
        let ground_y = terrain.surface_y(wheel_x);
        let penetration = (wheel_y + WHEEL_RADIUS) - ground_y;
        let mut grounded = false;
        let mut compression = 0.0f32;
        let mut slip_speed = 0.0f32;
        let share = if is_rear { 1.0 - p.front_share } else { p.front_share };
        let mut omega = if is_rear { wheel_omega_rear } else { wheel_omega_front };
        let surface = terrain.surface_kind_at(wheel_x);
        let suspension_k = SUSPENSION_K * p.suspension_scale;
        let suspension_c = SUSPENSION_C * p.suspension_scale;

        if penetration > 0.0 {
            grounded = true;
            compression = penetration.min(0.17);
            let slope = terrain.slope_at(wheel_x);
            let length = (slope * slope + 1.0).sqrt();
            let nx = slope / length; let ny = -1.0 / length;
            let tx = -ny; let ty = nx;
            let point_vx = vx - angular_velocity * offset_y;
            let point_vy = vy + angular_velocity * offset_x;
            let normal_velocity = point_vx * nx + point_vy * ny;
            let spring = suspension_k * penetration + if penetration > BUMP_STOP_TRAVEL {
                BUMP_STOP_K * p.suspension_scale * (penetration - BUMP_STOP_TRAVEL)
            } else { 0.0 };
            let damper = suspension_c * if normal_velocity < 0.0 { 1.3 } else { 0.85 };
            let normal_force = (spring - damper * normal_velocity).clamp(0.0, MAX_NORMAL_FORCE);
            if is_rear { rear_load += normal_force; } else { front_load += normal_force; }
            let tangent_velocity = point_vx * tx + point_vy * ty;

            let mut wheel_torque = engine_torque * share;
            if engine_braking > 0.0 && omega.abs() > 0.1 {
                wheel_torque -= sign(omega) * engine_braking * share;
            }
            if brake > 0.01 {
                let brake_direction = if omega.abs() > 0.5 { sign(omega) } else { sign(tangent_velocity) };
                wheel_torque -= brake_direction * BRAKE_TORQUE * share * brake;
            }
            if throttle < 0.02 && brake < 0.02 && omega.abs() > 0.2 {
                let surface_roll = match surface {
                    7 => 2.5, 6 => 2.2, 5 => 0.45, 2 => 1.55, 3 => 1.75, 4 => 1.2, 8 => 2.0,
                    _ => 1.35 - p.biome_grip * 0.35,
                };
                wheel_torque -= sign(omega) * ROLLING_TORQUE * surface_roll;
            }
            let mut new_omega = omega + (wheel_torque / WHEEL_INERTIA) * dt;
            if brake > 0.01 && omega * new_omega < 0.0 { new_omega = 0.0; }
            let slip = tangent_velocity - new_omega * WHEEL_RADIUS;
            let mut grip = TRACTION * p.biome_grip * p.grip_scale * tire_factor(p.tire_type, surface) * surface_grip(surface);
            // Excess slip digs in and temporarily lowers usable grip; easing the
            // throttle lets the contact patch recover on the next steps.
            let slip_ratio = (slip.abs() / 7.5).min(1.0);
            grip *= 1.0 - 0.22 * slip_ratio;
            let max_tire = grip * normal_force;
            // Implicit tire contact: account for wheel inertia and body mass
            // over this step so the stiff tire spring cannot chatter at 120 Hz.
            let effective_stiffness = TIRE_STIFFNESS / (
                1.0 + TIRE_STIFFNESS *
                    (WHEEL_RADIUS * WHEEL_RADIUS / WHEEL_INERTIA + 1.0 / p.mass) * dt
                );
            let tire_force = (-slip * effective_stiffness).clamp(-max_tire, max_tire);
            new_omega += (-tire_force * WHEEL_RADIUS / WHEEL_INERTIA) * dt;
            if brake > 0.01 && omega * new_omega < 0.0 { new_omega = 0.0; }
            new_omega = new_omega.clamp(-140.0, 140.0);
            omega = new_omega;
            slip_speed = (tangent_velocity - new_omega * WHEEL_RADIUS).abs();
            let cfx = nx * normal_force + tx * tire_force;
            let cfy = ny * normal_force + ty * tire_force;
            force_x += cfx; force_y += cfy;
            torque += offset_x * cfy - offset_y * cfx;
            if surface == 6 { force_x -= vx * 0.45; }
            if surface == 7 { force_x -= vx * 0.16; }
            let spin_delta = new_omega * dt;
            if is_rear { wheel_spin_rear += spin_delta; } else { wheel_spin_front += spin_delta; }
        } else {
            let mut air_wheel_torque = 0.0f32;
            if throttle > 0.01 {
                air_wheel_torque = engine_torque * share;
            } else if brake > 0.01 && omega.abs() > 0.2 {
                air_wheel_torque = -sign(omega) * BRAKE_TORQUE * 0.18 * share * brake;
            }
            omega += (air_wheel_torque / WHEEL_INERTIA) * dt;
            air_reaction -= air_wheel_torque * AIR_REACTION;
            omega *= (-0.65 * dt).exp();
            omega = omega.clamp(-140.0, 140.0);
            if is_rear { wheel_spin_rear += omega * dt; } else { wheel_spin_front += omega * dt; }
        }
        if is_rear {
            wheel_omega_rear = omega; rear_grounded = grounded;
            rear_compression = if grounded { compression } else { 0.0 };
            rear_slip_speed = if grounded { slip_speed } else { 0.0 };
        } else {
            wheel_omega_front = omega; front_grounded = grounded;
            front_compression = if grounded { compression } else { 0.0 };
            front_slip_speed = if grounded { slip_speed } else { 0.0 };
        }
    }

    let mut pi = 0;
    while pi < BODY_POINTS.len() {
        let local_x = BODY_POINTS[pi]; let local_y = BODY_POINTS[pi + 1]; pi += 2;
        let offset_x = local_x * cos_a - local_y * sin_a;
        let offset_y = local_x * sin_a + local_y * cos_a;
        let point_x = x + offset_x; let point_y = y + offset_y;
        let penetration = point_y - terrain.surface_y(point_x);
        if penetration <= 0.0 { continue; }
        let slope = terrain.slope_at(point_x);
        let length = (slope * slope + 1.0).sqrt();
        let nx = slope / length; let ny = -1.0 / length;
        let tx = -ny; let ty = nx;
        let point_vx = vx - angular_velocity * offset_y;
        let point_vy = vy + angular_velocity * offset_x;
        let normal_velocity = point_vx * nx + point_vy * ny;
        let mut normal_force = BODY_K * penetration - BODY_C * normal_velocity;
        if normal_force < 0.0 { normal_force = 0.0; }
        if normal_force > 60000.0 { normal_force = 60000.0; }
        let tangential_velocity = point_vx * tx + point_vy * ty;
        let friction_limit = 0.9 * normal_force;
        let friction = (-tangential_velocity * 1400.0).clamp(-friction_limit, friction_limit);
        let cfx = nx * normal_force + tx * friction;
        let cfy = ny * normal_force + ty * friction;
        force_x += cfx; force_y += cfy;
        torque += offset_x * cfy - offset_y * cfx;
    }

    if !rear_grounded && !front_grounded {
        airborne_time += dt;
        air_rotation += angular_velocity * dt;
        // Gas pitches the nose up (counter-clockwise, negative in y-down), brake
        // pitches it down. Authority scales linearly with the analogue slider value.
        let pitch_accel = -AIR_PITCH_GAS * throttle + AIR_PITCH_BRAKE * brake;
        torque += air_reaction.clamp(-30.0, 30.0) + pitch_accel * inertia;
        angular_velocity *= (-AIR_DAMPING * dt).exp();
    } else {
        if was_airborne && airborne_time > 0.08 {
            let rel_angle = wrap_angle(angle - terrain.slope_at(x).atan());
            let impact = vy.abs();
            if impact > 1.5 { land_impact = impact; }
            if !crashed && impact > LANDING_CRASH_SPEED && rel_angle.abs() > LANDING_CRASH_ANGLE {
                crashed = true;
                crash_cause = 1; // roof / driver impact on a bad landing
                angular_velocity *= 0.25;
            }
        }
        airborne_time = 0.0;
        air_rotation = 0.0;
    }

    let current_speed = (vx * vx + vy * vy).sqrt();
    if current_speed > 0.05 {
        let drag_force = DRAG * p.drag_scale * current_speed * current_speed;
        force_x -= (vx / current_speed) * drag_force;
        force_y -= (vy / current_speed) * drag_force;
    }
    vx += (force_x / mass) * dt;
    vy += (force_y / mass) * dt;
    angular_velocity += (torque / inertia) * dt;
    angular_velocity = angular_velocity.clamp(-MAX_ANGULAR_VELOCITY, MAX_ANGULAR_VELOCITY);
    if vx.abs() > MAX_SPEED { vx = if vx > 0.0 { 1.0 } else { -1.0 } * MAX_SPEED; }
    x += vx * dt; y += vy * dt; angle += angular_velocity * dt;
    if angle > PI || angle < -PI { angle -= TWO_PI * ((angle + PI) / TWO_PI).floor(); }
    let long_accel = if dt > 0.0 { (vx - prev_vx) / dt } else { 0.0 };

    if !crashed {
        if angle.abs() > 1.5 { flip_time += dt; } else { flip_time = (flip_time - dt * 2.0).max(0.0); }
        let mut roof_touching = false;
        if angle.cos() < 0.15 {
            let rc = angle.cos(); let rs = angle.sin();
            for rx in ROOF_POINTS {
                let rox = rx * rc - BODY_TOP * rs;
                let roy = rx * rs + BODY_TOP * rc;
                if y + roy > terrain.surface_y(x + rox) - 0.08 { roof_touching = true; break; }
            }
        }
        if roof_touching || flip_time > 1.4 {
            crashed = true;
            crash_cause = if roof_touching { 1 } else { 2 };
            angular_velocity *= 0.3;
        }
    }
    if x.is_finite() && y.is_finite() && angle.is_finite() && vx.is_finite() && vy.is_finite() && angular_velocity.is_finite() {
        safe_x = x.clamp(0.0, 5000.0);
    } else {
        x = safe_x; y = terrain.surface_y(safe_x) - WHEEL_Y - WHEEL_RADIUS;
        angle = 0.0; vx = 0.0; vy = 0.0; angular_velocity = 0.0;
        wheel_omega_rear = 0.0; wheel_omega_front = 0.0;
        crashed = false; crash_cause = 0;
        airborne_time = 0.0; flip_time = 0.0;
        rear_slip_speed = 0.0; front_slip_speed = 0.0;
        rear_compression = 0.0; front_compression = 0.0;
        rear_grounded = false; front_grounded = false;
    }
    let pitch = ((front_compression - rear_compression) / 0.17).clamp(-1.0, 1.0);
    write_state(s, x, y, angle, vx, vy, angular_velocity, wheel_spin_rear, wheel_spin_front,
        wheel_omega_rear, wheel_omega_front, throttle, brake, gear as f32, rpm, shift_timer,
        rear_slip_speed, front_slip_speed, rear_compression, front_compression,
        rear_grounded, front_grounded, crashed, crash_cause as f32, airborne_time, flip_time, safe_x,
        rear_load, front_load, long_accel, air_rotation, land_impact, pitch);
    let _ = shifting;
}

#[inline(always)]
fn wrap_angle(a: f32) -> f32 {
    let mut v = a;
    while v > PI { v -= TWO_PI; }
    while v < -PI { v += TWO_PI; }
    v
}

#[allow(clippy::too_many_arguments)]
fn write_state(s: &mut [f32], x: f32, y: f32, angle: f32, vx: f32, vy: f32, av: f32,
    wsr: f32, wsf: f32, wor: f32, wof: f32, throttle: f32, brake: f32, gear: f32,
    rpm: f32, shift_timer: f32, rslip: f32, fslip: f32, rcomp: f32, fcomp: f32,
    rground: bool, fground: bool, crashed: bool, cause: f32, air: f32, flip: f32, safe_x: f32,
    rear_load: f32, front_load: f32, long_accel: f32, air_rot: f32, land_impact: f32, roll: f32) {
    s[S_X] = x; s[S_Y] = y; s[S_ANGLE] = angle; s[S_VX] = vx; s[S_VY] = vy;
    s[S_AV] = av; s[S_WSR] = wsr; s[S_WSF] = wsf; s[S_WOR] = wor; s[S_WOF] = wof;
    s[S_THROTTLE] = throttle; s[S_BRAKE] = brake; s[S_GEAR] = gear; s[S_RPM] = rpm;
    s[S_SHIFT] = shift_timer; s[S_SHIFTING] = if shift_timer > 0.0 { 1.0 } else { 0.0 };
    s[S_REAR_SLIP] = rslip; s[S_FRONT_SLIP] = fslip; s[S_REAR_COMP] = rcomp; s[S_FRONT_COMP] = fcomp;
    s[S_REAR_GROUND] = if rground { 1.0 } else { 0.0 };
    s[S_FRONT_GROUND] = if fground { 1.0 } else { 0.0 };
    s[S_CRASHED] = if crashed { 1.0 } else { 0.0 };
    s[S_CRASH_CAUSE] = cause; s[S_AIR_TIME] = air; s[S_FLIP_TIME] = flip; s[S_SAFE_X] = safe_x;
    s[S_REAR_LOAD] = rear_load; s[S_FRONT_LOAD] = front_load;
    s[S_LONG_ACCEL] = long_accel; s[S_AIR_ROT] = air_rot;
    s[S_LAND_IMPACT] = land_impact; s[S_ROLL] = roll;
    for i in 33..STATE_LEN { s[i] = 0.0; }
}

/// Fuel burn model shared by gameplay and the Kotlin fallback.
pub fn fuel_step(fuel: f32, max_fuel: f32, dt: f32, gas: f32, rpm: f32, speed: f32, burn_factor: f32) -> f32 {
    if fuel <= 0.0 { return 0.0; }
    let rpm_factor = 0.55 + 0.65 * ((rpm - IDLE_RPM) / (REDLINE_RPM - IDLE_RPM)).clamp(0.0, 1.0);
    let load = 0.45 + gas.clamp(0.0, 1.0) * 2.45 * rpm_factor + (speed / 30.0).clamp(0.0, 1.0) * 0.35;
    (fuel - load * burn_factor * dt).clamp(0.0, max_fuel)
}

/// Circle pickup test used for coins and fuel cans.
pub fn pickup_hit(car_x: f32, car_y: f32, item_x: f32, item_y: f32, radius: f32) -> bool {
    let dx = car_x - item_x;
    let dy = car_y - item_y;
    dx * dx + dy * dy < radius * radius
}

// ---- C ABI used by jni/jni_bridge.c and host benchmarks/tests ----

#[no_mangle]
pub extern "C" fn rr_car_step(
    state: *mut f32,
    seed: i32, biome: i32, biome_grip: f32,
    engine_scale: f32, grip_scale: f32, suspension_scale: f32,
    mass: f32, inertia: f32, front_axle: f32, rear_axle: f32,
    front_share: f32, drag_scale: f32, tire_type: i32,
    dt: f32, gas: f32, brake: f32,
) {
    if state.is_null() { return; }
    let s = unsafe { std::slice::from_raw_parts_mut(state, STATE_LEN) };
    let p = Params { seed, biome, biome_grip, engine_scale, grip_scale, suspension_scale,
        mass, inertia, front_axle, rear_axle, front_share, drag_scale, tire_type };
    car_step(s, &p, dt, gas, brake);
}

#[no_mangle]
pub extern "C" fn rr_fuel_step(fuel: f32, max_fuel: f32, dt: f32, gas: f32, rpm: f32, speed: f32, burn_factor: f32) -> f32 {
    fuel_step(fuel, max_fuel, dt, gas, rpm, speed, burn_factor)
}

#[no_mangle]
pub extern "C" fn rr_pickup_hit(car_x: f32, car_y: f32, item_x: f32, item_y: f32, radius: f32) -> i32 {
    if pickup_hit(car_x, car_y, item_x, item_y, radius) { 1 } else { 0 }
}

#[no_mangle]
pub extern "C" fn rr_terrain_height(seed: i32, biome: i32, x: f32) -> f32 {
    Terrain::new(seed, biome).surface_y(x)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn params() -> Params {
        Params { seed: 2024, biome: 0, biome_grip: 1.0, engine_scale: 1.0, grip_scale: 1.0,
            suspension_scale: 1.0, mass: 130.0, inertia: 58.0, front_axle: 0.72, rear_axle: 0.72,
            front_share: 0.36, drag_scale: 1.0, tire_type: 0 }
    }

    #[test]
    fn terrain_is_flat_at_start_and_curvy_later() {
        let t = Terrain::new(2024, 0);
        assert!(t.surface_y(0.0).abs() < 0.25);
        assert!(t.surface_y(240.0).abs() > 1.0);
        for biome in 0..3 {
            let tr = Terrain::new(2024, biome);
            assert!(tr.surface_y(100.0).is_finite());
        }
    }

    #[test]
    fn car_drives_and_stays_finite() {
        let p = params();
        let t = Terrain::new(2024, 0);
        let mut s = [0.0f32; STATE_LEN];
        s[S_X] = 4.0; s[S_Y] = t.surface_y(4.0) - WHEEL_Y - WHEEL_RADIUS; s[S_SAFE_X] = 4.0;
        for _ in 0..1200 { car_step(&mut s, &p, 1.0 / 120.0, 1.0, 0.0); }
        assert!(s[S_X] > 20.0 && s[S_Y].is_finite());
    }

    #[test]
    fn air_gas_and_brake_pitch_proportionally() {
        let p = params();
        let t = Terrain::new(2024, 0);
        let run = |gas: f32, brake: f32, steps: usize| -> [f32; STATE_LEN] {
            let mut s = [0.0f32; STATE_LEN];
            s[S_X] = 95.0; s[S_Y] = t.surface_y(95.0) - 6.0; s[S_SAFE_X] = 95.0;
            for _ in 0..steps { car_step(&mut s, &p, 1.0 / 120.0, gas, brake); }
            s
        };
        let low = run(0.2, 0.0, 40);
        let high = run(0.8, 0.0, 40);
        assert!(low[S_AV] < -0.1 && high[S_AV] < low[S_AV] * 2.0);
        let brake = run(0.0, 0.8, 40);
        assert!(brake[S_AV] > 0.1);
    }

    #[test]
    fn partial_throttle_climbs_and_zero_rolls_back() {
        let p = params();
        let t = Terrain::new(2024, 0);
        let mut partial = [0.0f32; STATE_LEN];
        let mut idle = [0.0f32; STATE_LEN];
        let start_x = 248.0;
        for s in [&mut partial, &mut idle] {
            s[S_X] = start_x; s[S_Y] = t.surface_y(start_x) - WHEEL_Y - WHEEL_RADIUS;
            s[S_SAFE_X] = start_x;
        }
        for _ in 0..360 {
            car_step(&mut partial, &p, 1.0 / 120.0, 0.40, 0.0);
            car_step(&mut idle, &p, 1.0 / 120.0, 0.0, 0.0);
        }
        assert!(partial[S_X] > start_x + 4.0, "partial x={}", partial[S_X]);
        assert!(idle[S_X] < start_x - 0.5, "idle x={}", idle[S_X]);
    }

    #[test]
    fn suspension_compresses_weight_transfers_and_bad_landing_crashes() {
        let p = params();
        let t = Terrain::new(2024, 0);
        let mut rest = [0.0f32; STATE_LEN];
        rest[S_X] = 4.0; rest[S_Y] = t.surface_y(4.0) - WHEEL_Y - WHEEL_RADIUS - 1.2;
        rest[S_SAFE_X] = 4.0;
        let mut max_comp = 0.0f32;
        for _ in 0..240 {
            car_step(&mut rest, &p, 1.0 / 120.0, 0.0, 0.0);
            max_comp = max_comp.max(rest[S_REAR_COMP]);
        }
        assert!(max_comp > 0.03, "suspension should compress on drop: {}", max_comp);
        // Acceleration transfers load to the rear, braking to the front.
        let mut acc = [0.0f32; STATE_LEN];
        acc[S_X] = 4.0; acc[S_Y] = t.surface_y(4.0) - WHEEL_Y - WHEEL_RADIUS; acc[S_SAFE_X] = 4.0;
        for _ in 0..120 { car_step(&mut acc, &p, 1.0 / 120.0, 1.0, 0.0); }
        assert!(acc[S_REAR_LOAD] > acc[S_FRONT_LOAD]);
        let mut brake = acc;
        for _ in 0..60 { car_step(&mut brake, &p, 1.0 / 120.0, 0.0, 1.0); }
        assert!(brake[S_FRONT_LOAD] > brake[S_REAR_LOAD]);
        // Roof-first landing at speed is a crash.
        let mut crash = [0.0f32; STATE_LEN];
        crash[S_X] = 4.0; crash[S_Y] = t.surface_y(4.0) - 2.0; crash[S_ANGLE] = PI;
        crash[S_VY] = 10.0; crash[S_SAFE_X] = 4.0;
        for _ in 0..120 { car_step(&mut crash, &p, 1.0 / 120.0, 0.0, 0.0); }
        assert!(crash[S_CRASHED] > 0.5 && crash[S_CRASH_CAUSE] as i32 == 1);
    }

    #[test]
    fn fuel_and_pickup_logic() {
        let f = fuel_step(100.0, 100.0, 1.0, 1.0, 5000.0, 20.0, 1.0);
        assert!(f < 100.0 && f > 90.0);
        assert!(pickup_hit(0.5, 0.0, 0.0, 0.0, 1.0));
        assert!(!pickup_hit(2.0, 0.0, 0.0, 0.0, 1.0));
    }
}
