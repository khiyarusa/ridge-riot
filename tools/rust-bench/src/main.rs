use ridge_bench::{Car, Terrain};
use std::hint::black_box;
use std::time::Instant;

fn main() {
    let terrain = Terrain::new(2024);
    // Terrain sampling benchmark: same surfaceY() hot path used per wheel/contact.
    let samples = 2_000_000usize;
    let mut acc = 0.0f32;
    for i in 0..10_000 { acc += black_box(terrain.surface_y(i as f32 * 0.37)); }
    let t0 = Instant::now();
    for i in 0..samples {
        acc += black_box(terrain.surface_y((i as f32) * 0.37));
    }
    let terrain_ns = t0.elapsed().as_nanos() as f64 / samples as f64;
    black_box(acc);

    // Physics benchmark matching Stage01PhysicsTest: 3000 warmup + 20000 measured.
    let mut car = Car::new(&terrain, 4.0);
    for _ in 0..3000 { car.update(&terrain, 1.0 / 120.0, 1.0, 0.0); }
    let steps = 20_000usize;
    let t1 = Instant::now();
    for _ in 0..steps {
        car.update(&terrain, 1.0 / 120.0, 1.0, 0.0);
    }
    let elapsed_ns = t1.elapsed().as_nanos() as f64;
    let step_ns = elapsed_ns / steps as f64;
    // Repeat for stability.
    let run = |label: &str| {
        let mut c = Car::new(&terrain, 4.0);
        for _ in 0..3000 { c.update(&terrain, 1.0 / 120.0, 1.0, 0.0); }
        let start = Instant::now();
        for _ in 0..steps { c.update(&terrain, 1.0 / 120.0, 1.0, 0.0); }
        let ns = start.elapsed().as_nanos() as f64 / steps as f64;
        println!("RUST_BENCH {} steps={} ms_per_step={:.6} x_final={:.3} y_final={:.3}", label, steps, ns / 1_000_000.0, c.terrain_x(), c.terrain_y());
    };
    println!("RUST_BENCH terrain_samples={} ns_per_sample={:.3}", samples, terrain_ns);
    println!("RUST_BENCH main steps={} ms_per_step={:.6} total_ms={:.3} x_final={:.3} y_final={:.3}", steps, step_ns / 1_000_000.0, elapsed_ns / 1_000_000.0, car.terrain_x(), car.terrain_y());
    run("repeat1");
    run("repeat2");
}
