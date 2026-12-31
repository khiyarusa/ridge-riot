#include <jni.h>
#include <stdint.h>

extern void rr_car_step(
    float* state, int32_t seed, int32_t biome, float biome_grip,
    float engine_scale, float grip_scale, float suspension_scale,
    float mass, float inertia, float front_axle, float rear_axle,
    float front_share, float drag_scale, int32_t tire_type,
    float dt, float gas, float brake);
extern float rr_fuel_step(float fuel, float max_fuel, float dt, float gas, float rpm, float speed, float burn_factor);
extern int32_t rr_pickup_hit(float car_x, float car_y, float item_x, float item_y, float radius);

JNIEXPORT void JNICALL Java_com_qoder_climbcar_game_NativeCore_nativeStep(
    JNIEnv* env, jclass cls, jfloatArray arr,
    jint seed, jint biome, jfloat biomeGrip,
    jfloat engineScale, jfloat gripScale, jfloat suspensionScale,
    jfloat mass, jfloat inertia, jfloat frontAxle, jfloat rearAxle,
    jfloat frontShare, jfloat dragScale, jint tireType,
    jfloat dt, jfloat gas, jfloat brake)
{
    (void)cls;
    jfloat buf[32];
    (*env)->GetFloatArrayRegion(env, arr, 0, 32, buf);
    rr_car_step(buf, seed, biome, biomeGrip, engineScale, gripScale, suspensionScale,
        mass, inertia, frontAxle, rearAxle, frontShare, dragScale, tireType, dt, gas, brake);
    (*env)->SetFloatArrayRegion(env, arr, 0, 32, buf);
}

JNIEXPORT jfloat JNICALL Java_com_qoder_climbcar_game_NativeCore_nativeFuelStep(
    JNIEnv* env, jclass cls, jfloat fuel, jfloat maxFuel, jfloat dt,
    jfloat gas, jfloat rpm, jfloat speed, jfloat burnFactor)
{
    (void)env; (void)cls;
    return rr_fuel_step(fuel, maxFuel, dt, gas, rpm, speed, burnFactor);
}

JNIEXPORT jboolean JNICALL Java_com_qoder_climbcar_game_NativeCore_nativePickupHit(
    JNIEnv* env, jclass cls, jfloat carX, jfloat carY, jfloat itemX, jfloat itemY, jfloat radius)
{
    (void)env; (void)cls;
    return rr_pickup_hit(carX, carY, itemX, itemY, radius) ? JNI_TRUE : JNI_FALSE;
}
