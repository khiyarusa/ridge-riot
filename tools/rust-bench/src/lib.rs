//! Faithful Rust port of the Ridge Riot meadow terrain + CORAL car step.
//! Used ONLY as the stage 02 Rust-vs-Kotlin core gate benchmark; it is not
//! shipped in the APK.  The APK stays pure Kotlin because the measured gain
//! does not pay for JNI + native library size (see docs/rebuild/stage-02-rust-bench.md).

use std::f32::consts::PI;

const KIND_RAMP: i32 = 0;
const KIND_HILL: i32 = 1;
const KIND_WHOOPS: i32 = 2;
const KIND_VALLEY: i32 = 3;
const KIND_BRIDGE: i32 = 4;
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
const AIR_REACTION: f32 = 0.05;
const AIR_DAMPING: f32 = 0.08;
const DRAG: f32 = 1.15;
const MAX_ANGULAR_VELOCITY: f32 = 9.0;
const MAX_SPEED: f32 = 33.0;
const SHIFT_CUT: f32 = 0.16;
const SLOPE_DELTA: f32 = 0.12;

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

pub struct Terrain { pub seed: i32, course_end: f32 }

impl Terrain {
    pub fn new(seed: i32) -> Self {
        let mut end = 0.0f32;
        for f in MEADOW.iter() { if f.end > end { end = f.end; } }
        Terrain { seed, course_end: end + 16.0 }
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
        let mut elevation = blend * 1.0 * (
            1.85 * self.noise(x, 34.0) +
                0.85 * self.noise(x + 17.3, 13.0) +
                0.32 * self.noise(x + 91.7, 4.6)
        );
        for f in MEADOW.iter() {
            elevation += feature_elevation(f, x);
        }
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
        for f in MEADOW.iter() {
            if x > f.start && x < f.end {
                return match f.kind {
                    KIND_BRIDGE => 1,
                    KIND_WATER => 2,
                    KIND_MUD => 3,
                    _ => 0,
                };
            }
        }
        0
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
        KIND_RAMP => {
            if t < 0.74 { f.height * smooth_step01(t / 0.74) }
            else { f.height * (1.0 - smooth_step01((t - 0.74) / 0.26)) }
        }
        KIND_HILL => f.height * 0.5 * (1.0 - (TWO_PI * t).cos()),
        KIND_WHOOPS => {
            let envelope = (ONE_PI * t).sin();
            f.height * (TWO_PI * f.bumps as f32 * t).sin() * envelope
        }
        KIND_VALLEY => {
            let s = (ONE_PI * t).sin();
            f.height * s * s
        }
        KIND_BRIDGE => f.height * (ONE_PI * t).sin(),
        KIND_WATER => {
            let s = (ONE_PI * t).sin();
            f.height * s * s
        }
        KIND_MUD => {
            let s = (ONE_PI * t).sin();
            f.height * s * s
        }
        _ => 0.0,
    }
}

fn rpm_for_wheel_omega(wheel_omega: f32, gear: i32) -> f32 {
    let ratio = GEAR_RATIOS[gear.clamp(0, 6) as usize];
    let rpm = wheel_omega.abs() / (2.0 * PI) * ratio * 3.90 * 60.0;
    rpm.clamp(0.0, 6800.0 * 1.08)
}

fn gear_factor(gear: i32) -> f32 {
    let ratio = GEAR_RATIOS[gear.clamp(0, 6) as usize];
    0.45 + 0.55 * (ratio / GEAR_RATIOS[0])
}

fn torque_factor(rpm: f32) -> f32 {
    let t = ((rpm - 900.0) / (6800.0 - 900.0)).clamp(0.0, 1.2);
    (0.62 + 0.75 * t - 0.52 * t * t).clamp(0.45, 1.0)
}

fn sign(x: f32) -> f32 {
    if x > 0.0 { 1.0 } else if x < 0.0 { -1.0 } else { 0.0 }
}

fn surface_grip(kind: i32) -> f32 {
    match kind { 2 => 0.88, 3 => 0.82, _ => 1.0 }
}

pub struct Car {
    pub x: f32,
    pub y: f32,
    pub angle: f32,
    pub vx: f32,
    pub vy: f32,
    pub angular_velocity: f32,
    wheel_spin_rear: f32,
    wheel_spin_front: f32,
    wheel_omega_rear: f32,
    wheel_omega_front: f32,
    throttle: f32,
    brake_input: f32,
    gear: i32,
    rpm: f32,
    shift_timer: f32,
    shifting: bool,
    rear_slip_speed: f32,
    front_slip_speed: f32,
    rear_compression: f32,
    front_compression: f32,
    rear_grounded: bool,
    front_grounded: bool,
    crashed: bool,
    crash_cause: i32,
    airborne_time: f32,
    flip_time: f32,
    safe_x: f32,
}

impl Car {
    pub fn new(terrain: &Terrain, start_x: f32) -> Self {
        Car {
            x: start_x,
            y: terrain.surface_y(start_x) - WHEEL_Y - WHEEL_RADIUS,
            angle: 0.0, vx: 0.0, vy: 0.0, angular_velocity: 0.0,
            wheel_spin_rear: 0.0, wheel_spin_front: 0.0,
            wheel_omega_rear: 0.0, wheel_omega_front: 0.0,
            throttle: 0.0, brake_input: 0.0,
            gear: 0, rpm: 900.0, shift_timer: 0.0, shifting: false,
            rear_slip_speed: 0.0, front_slip_speed: 0.0,
            rear_compression: 0.0, front_compression: 0.0,
            rear_grounded: false, front_grounded: false,
            crashed: false, crash_cause: 0,
            airborne_time: 0.0, flip_time: 0.0, safe_x: start_x,
        }
    }

    #[inline(always)]
    pub fn is_airborne(&self) -> bool { !self.rear_grounded && !self.front_grounded }

    #[inline(always)]
    fn slope_at(terrain: &Terrain, x: f32) -> f32 {
        (terrain.surface_y(x + SLOPE_DELTA) - terrain.surface_y(x - SLOPE_DELTA)) / (2.0 * SLOPE_DELTA)
    }

    pub fn update(&mut self, terrain: &Terrain, dt: f32, gas_input: f32, brake_input: f32) {
        let throttle = gas_input.clamp(0.0, 1.0);
        let brake = brake_input.clamp(0.0, 1.0);
        self.throttle = throttle;
        self.brake_input = brake;

        let (cos_a, sin_a) = (self.angle.cos(), self.angle.sin());
        let mass = 130.0f32;
        let inertia = 58.0f32;
        let mut force_x = 0.0f32;
        let mut force_y = mass * GRAVITY;
        let mut torque = 0.0f32;
        let mut air_reaction = 0.0f32;

        self.shift_timer = (self.shift_timer - dt).max(0.0);
        self.shifting = self.shift_timer > 0.0;
        let average_omega = (self.wheel_omega_rear + self.wheel_omega_front) * 0.5;
        let target_rpm = rpm_for_wheel_omega(average_omega, self.gear).clamp(900.0, 6800.0);
        self.rpm += (target_rpm - self.rpm) * (1.0 - (-9.0 * dt).exp());
        if !self.shifting && !self.is_airborne() {
            if self.rpm > 6250.0 && self.gear < 6 {
                self.gear += 1;
                self.shift_timer = SHIFT_CUT;
                self.rpm *= 0.72;
            } else if self.rpm < 1550.0 && self.gear > 0 {
                self.gear -= 1;
                self.shift_timer = SHIFT_CUT * 0.55;
                self.rpm *= 1.22;
            }
        }
        self.shifting = self.shift_timer > 0.0;

        let gear_factor = gear_factor(self.gear);
        let torque_factor = torque_factor(self.rpm);
        let engine_torque = if !self.shifting {
            ENGINE_TORQUE * 1.0 * gear_factor * torque_factor * throttle * (1.0 - brake * 0.85)
        } else { 0.0 };
        let engine_braking = if throttle < 0.02 && brake < 0.02 && average_omega.abs() > 0.5 {
            ENGINE_BRAKE_TORQUE * 1.0 * gear_factor
        } else { 0.0 };

        for index in 0..2 {
            let is_rear = index == 0;
            let local_x = if is_rear { -0.72 } else { 0.72 };
            let offset_x = local_x * cos_a - WHEEL_Y * sin_a;
            let offset_y = local_x * sin_a + WHEEL_Y * cos_a;
            let wheel_x = self.x + offset_x;
            let wheel_y = self.y + offset_y;
            let ground_y = terrain.surface_y(wheel_x);
            let penetration = (wheel_y + WHEEL_RADIUS) - ground_y;
            let mut grounded = false;
            let mut compression = 0.0f32;
            let mut slip_speed = 0.0f32;
            let share = if is_rear { 0.64 } else { 0.36 };
            let mut omega = if is_rear { self.wheel_omega_rear } else { self.wheel_omega_front };
            let surface = terrain.surface_kind_at(wheel_x);
            let suspension_k = SUSPENSION_K * 1.0;
            let suspension_c = SUSPENSION_C * 1.0;

            if penetration > 0.0 {
                grounded = true;
                compression = penetration.min(0.17);
                let slope = Self::slope_at(terrain, wheel_x);
                let length = (slope * slope + 1.0).sqrt();
                let nx = slope / length;
                let ny = -1.0 / length;
                let tx = -ny;
                let ty = nx;
                let point_vx = self.vx - self.angular_velocity * offset_y;
                let point_vy = self.vy + self.angular_velocity * offset_x;
                let normal_velocity = point_vx * nx + point_vy * ny;
                let spring = suspension_k * penetration + if penetration > BUMP_STOP_TRAVEL {
                    BUMP_STOP_K * 1.0 * (penetration - BUMP_STOP_TRAVEL)
                } else { 0.0 };
                let damper = suspension_c * if normal_velocity < 0.0 { 1.3 } else { 0.85 };
                let normal_force = (spring - damper * normal_velocity).clamp(0.0, MAX_NORMAL_FORCE);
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
                        3 => 2.5,
                        2 => 2.2,
                        4 => 0.45,
                        _ => 1.35 - 1.0 * 0.35,
                    };
                    wheel_torque -= sign(omega) * ROLLING_TORQUE * surface_roll;
                }

                let mut new_omega = omega + (wheel_torque / WHEEL_INERTIA) * dt;
                if brake > 0.01 && omega * new_omega < 0.0 { new_omega = 0.0; }
                let slip = tangent_velocity - new_omega * WHEEL_RADIUS;
                let grip = TRACTION * 1.0 * 1.0 * 1.0 * surface_grip(surface);
                let max_tire = grip * normal_force;
                let tire_force = (-slip * TIRE_STIFFNESS).clamp(-max_tire, max_tire);
                new_omega += (-tire_force * WHEEL_RADIUS / WHEEL_INERTIA) * dt;
                if brake > 0.01 && omega * new_omega < 0.0 { new_omega = 0.0; }
                new_omega = new_omega.clamp(-140.0, 140.0);
                omega = new_omega;
                slip_speed = slip.abs();

                let contact_force_x = nx * normal_force + tx * tire_force;
                let contact_force_y = ny * normal_force + ty * tire_force;
                force_x += contact_force_x;
                force_y += contact_force_y;
                torque += offset_x * contact_force_y - offset_y * contact_force_x;
                if surface == 2 { force_x -= self.vx * 0.45; }
                if surface == 3 { force_x -= self.vx * 0.16; }
                let spin_delta = new_omega * dt;
                if is_rear { self.wheel_spin_rear += spin_delta; } else { self.wheel_spin_front += spin_delta; }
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
                if is_rear { self.wheel_spin_rear += omega * dt; } else { self.wheel_spin_front += omega * dt; }
            }

            if is_rear {
                self.wheel_omega_rear = omega;
                self.rear_grounded = grounded;
                self.rear_compression = if grounded { compression } else { 0.0 };
                self.rear_slip_speed = if grounded { slip_speed } else { 0.0 };
            } else {
                self.wheel_omega_front = omega;
                self.front_grounded = grounded;
                self.front_compression = if grounded { compression } else { 0.0 };
                self.front_slip_speed = if grounded { slip_speed } else { 0.0 };
            }
        }

        let mut point_index = 0;
        while point_index < BODY_POINTS.len() {
            let local_x = BODY_POINTS[point_index];
            let local_y = BODY_POINTS[point_index + 1];
            point_index += 2;
            let offset_x = local_x * cos_a - local_y * sin_a;
            let offset_y = local_x * sin_a + local_y * cos_a;
            let point_x = self.x + offset_x;
            let point_y = self.y + offset_y;
            let penetration = point_y - terrain.surface_y(point_x);
            if penetration <= 0.0 { continue; }
            let slope = Self::slope_at(terrain, point_x);
            let length = (slope * slope + 1.0).sqrt();
            let nx = slope / length;
            let ny = -1.0 / length;
            let tx = -ny;
            let ty = nx;
            let point_vx = self.vx - self.angular_velocity * offset_y;
            let point_vy = self.vy + self.angular_velocity * offset_x;
            let normal_velocity = point_vx * nx + point_vy * ny;
            let mut normal_force = BODY_K * penetration - BODY_C * normal_velocity;
            if normal_force < 0.0 { normal_force = 0.0; }
            if normal_force > 60000.0 { normal_force = 60000.0; }
            let tangential_velocity = point_vx * tx + point_vy * ty;
            let friction_limit = 0.9 * normal_force;
            let friction = (-tangential_velocity * 1400.0).clamp(-friction_limit, friction_limit);
            let contact_force_x = nx * normal_force + tx * friction;
            let contact_force_y = ny * normal_force + ty * friction;
            force_x += contact_force_x;
            force_y += contact_force_y;
            torque += offset_x * contact_force_y - offset_y * contact_force_x;
        }

        if self.is_airborne() {
            self.airborne_time += dt;
            torque += air_reaction.clamp(-42.0, 42.0);
            self.angular_velocity *= (-AIR_DAMPING * dt).exp();
        } else {
            self.airborne_time = 0.0;
        }

        let current_speed = (self.vx * self.vx + self.vy * self.vy).sqrt();
        if current_speed > 0.05 {
            let drag_force = DRAG * 1.0 * current_speed * current_speed;
            force_x -= (self.vx / current_speed) * drag_force;
            force_y -= (self.vy / current_speed) * drag_force;
        }

        self.vx += (force_x / mass) * dt;
        self.vy += (force_y / mass) * dt;
        self.angular_velocity += (torque / inertia) * dt;
        self.angular_velocity = self.angular_velocity.clamp(-MAX_ANGULAR_VELOCITY, MAX_ANGULAR_VELOCITY);
        if self.vx.abs() > MAX_SPEED {
            self.vx = if self.vx > 0.0 { 1.0 } else { -1.0 } * MAX_SPEED;
        }
        self.x += self.vx * dt;
        self.y += self.vy * dt;
        self.angle += self.angular_velocity * dt;
        if self.angle > PI || self.angle < -PI {
            self.angle -= TWO_PI * ((self.angle + PI) / TWO_PI).floor();
        }

        if !self.crashed {
            if self.angle.abs() > 1.5 { self.flip_time += dt; }
            else { self.flip_time = (self.flip_time - dt * 2.0).max(0.0); }
            let mut roof_touching = false;
            let upright = self.angle.cos();
            if upright < 0.15 {
                let roof_cos = self.angle.cos();
                let roof_sin = self.angle.sin();
                for roof_x in ROOF_POINTS {
                    let roof_offset_x = roof_x * roof_cos - BODY_TOP * roof_sin;
                    let roof_offset_y = roof_x * roof_sin + BODY_TOP * roof_cos;
                    if self.y + roof_offset_y > terrain.surface_y(self.x + roof_offset_x) - 0.08 {
                        roof_touching = true;
                        break;
                    }
                }
            }
            if roof_touching || self.flip_time > 1.4 {
                self.crashed = true;
                self.crash_cause = if roof_touching { 1 } else { 2 };
                self.angular_velocity *= 0.3;
            }
        }

        if self.x.is_finite() && self.y.is_finite() && self.angle.is_finite() &&
            self.vx.is_finite() && self.vy.is_finite() && self.angular_velocity.is_finite() {
            self.safe_x = self.x.clamp(0.0, 5000.0);
        } else {
            self.x = self.safe_x;
            self.y = terrain.surface_y(self.safe_x) - WHEEL_Y - WHEEL_RADIUS;
            self.angle = 0.0; self.vx = 0.0; self.vy = 0.0; self.angular_velocity = 0.0;
            self.wheel_omega_rear = 0.0; self.wheel_omega_front = 0.0;
            self.crashed = false;
        }
    }

    pub fn terrain_x(&self) -> f32 { self.x }
    pub fn terrain_y(&self) -> f32 { self.y }
}

/// C ABI entry points mirroring what JNI would call per fixed step.  Only used
/// to measure the size of a realistic release native library.
#[no_mangle]
pub extern "C" fn ridge_terrain_height(seed: i32, x: f32) -> f32 {
    Terrain::new(seed).surface_y(x)
}

#[no_mangle]
pub extern "C" fn ridge_step(
    seed: i32,
    state: *mut f32,
    count: i32,
    dt: f32,
    gas: f32,
    brake: f32,
) -> f32 {
    if state.is_null() || count <= 0 { return 0.0; }
    let terrain = Terrain::new(seed);
    let s = unsafe { std::slice::from_raw_parts_mut(state, count as usize) };
    let mut car = Car::new(&terrain, if s[0] == 0.0 { 4.0 } else { s[0] });
    for _ in 0..count {
        car.update(&terrain, dt, gas, brake);
    }
    s[0] = car.x; s[1] = car.y;
    car.x
}
