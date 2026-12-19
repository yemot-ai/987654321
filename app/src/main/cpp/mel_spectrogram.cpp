#include <jni.h>
#include <cmath>
#include <vector>
#include <algorithm>
#include <cstdint>

#if defined(__ARM_NEON) || defined(__ARM_NEON__)
#include <arm_neon.h>
#define USE_NEON 1
#else
#define USE_NEON 0
#endif

namespace {

constexpr int N_FFT = 512;
constexpr int WIN_LENGTH = 400; // 25ms @ 16kHz
constexpr int HOP_LENGTH = 160; // 10ms @ 16kHz
constexpr int N_MELS = 80;
constexpr float SAMPLE_RATE = 16000.0f;
constexpr float PI_F = 3.14159265358979323846f;

inline float hzToMel(float hz) {
    return 2595.0f * std::log10(1.0f + hz / 700.0f);
}

inline float melToHz(float mel) {
    return 700.0f * (std::pow(10.0f, mel / 2595.0f) - 1.0f);
}

// Fast dot product with ARM NEON acceleration when available
float dotProduct(const float* a, const float* b, int n) {
    float sum = 0.0f;
    int i = 0;
#if USE_NEON
    float32x4_t acc = vdupq_n_f32(0.0f);
    for (; i <= n - 4; i += 4) {
        float32x4_t va = vld1q_f32(a + i);
        float32x4_t vb = vld1q_f32(b + i);
        acc = vmlaq_f32(acc, va, vb);
    }
    float temp[4];
    vst1q_f32(temp, acc);
    sum = temp[0] + temp[1] + temp[2] + temp[3];
#endif
    for (; i < n; ++i) {
        sum += a[i] * b[i];
    }
    return sum;
}

// In-place radix-2 Cooley-Tukey FFT
void fftRadix2(std::vector<float>& real, std::vector<float>& imag) {
    const int n = static_cast<int>(real.size());
    int j = 0;
    for (int i = 1; i < n; ++i) {
        int bit = n >> 1;
        for (; j & bit; bit >>= 1) {
            j ^= bit;
        }
        j ^= bit;
        if (i < j) {
            std::swap(real[i], real[j]);
            std::swap(imag[i], imag[j]);
        }
    }
    for (int len = 2; len <= n; len <<= 1) {
        float ang = -2.0f * PI_F / static_cast<float>(len);
        float wlenR = std::cos(ang);
        float wlenI = std::sin(ang);
        for (int i = 0; i < n; i += len) {
            float wR = 1.0f;
            float wI = 0.0f;
            int half = len >> 1;
            for (int k = 0; k < half; ++k) {
                float uR = real[i + k];
                float uI = imag[i + k];
                float vR = real[i + k + half] * wR - imag[i + k + half] * wI;
                float vI = real[i + k + half] * wI + imag[i + k + half] * wR;
                real[i + k] = uR + vR;
                imag[i + k] = uI + vI;
                real[i + k + half] = uR - vR;
                imag[i + k + half] = uI - vI;
                float nextWR = wR * wlenR - wI * wlenI;
                wI = wR * wlenI + wI * wlenR;
                wR = nextWR;
            }
        }
    }
}

std::vector<std::vector<float>> buildMelFilterbank() {
    const int nFreqs = N_FFT / 2 + 1;
    float minMel = hzToMel(0.0f);
    float maxMel = hzToMel(SAMPLE_RATE / 2.0f);

    std::vector<float> melPoints(N_MELS + 2);
    for (int i = 0; i < N_MELS + 2; ++i) {
        float mel = minMel + (maxMel - minMel) * static_cast<float>(i) / static_cast<float>(N_MELS + 1);
        melPoints[i] = melToHz(mel);
    }

    std::vector<int> bins(N_MELS + 2);
    for (int i = 0; i < N_MELS + 2; ++i) {
        bins[i] = static_cast<int>(std::floor((N_FFT + 1) * melPoints[i] / SAMPLE_RATE));
        bins[i] = std::clamp(bins[i], 0, nFreqs - 1);
    }

    std::vector<std::vector<float>> filters(N_MELS, std::vector<float>(nFreqs, 0.0f));
    for (int m = 1; m <= N_MELS; ++m) {
        int left = bins[m - 1];
        int center = bins[m];
        int right = bins[m + 1];
        if (center > left) {
            for (int k = left; k < center; ++k) {
                filters[m - 1][k] = static_cast<float>(k - left) / static_cast<float>(center - left);
            }
        }
        if (right > center) {
            for (int k = center; k <= right; ++k) {
                filters[m - 1][k] = static_cast<float>(right - k) / static_cast<float>(right - center);
            }
        }
    }
    return filters;
}

} // namespace

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_yemot_offlinemusic_engine_NativeFeatureExtractor_computeLogMelNative(
    JNIEnv* env,
    jobject /* this */,
    jfloatArray pcmSamples
) {
    jsize numSamples = env->GetArrayLength(pcmSamples);
    if (numSamples < WIN_LENGTH) {
        return env->NewFloatArray(0);
    }

    jfloat* samples = env->GetFloatArrayElements(pcmSamples, nullptr);
    if (!samples) {
        return env->NewFloatArray(0);
    }

    static const std::vector<std::vector<float>> melFilters = buildMelFilterbank();
    static const std::vector<float> hannWindow = []() {
        std::vector<float> w(WIN_LENGTH);
        for (int i = 0; i < WIN_LENGTH; ++i) {
            w[i] = 0.5f * (1.0f - std::cos(2.0f * PI_F * i / static_cast<float>(WIN_LENGTH - 1)));
        }
        return w;
    }();

    int numFrames = 1 + (numSamples - WIN_LENGTH) / HOP_LENGTH;
    std::vector<float> output(N_MELS * numFrames, 0.0f);

    std::vector<float> real(N_FFT, 0.0f);
    std::vector<float> imag(N_FFT, 0.0f);
    const int nFreqs = N_FFT / 2 + 1;
    std::vector<float> power(nFreqs, 0.0f);

    float maxLogVal = -10.0f;

    for (int f = 0; f < numFrames; ++f) {
        int offset = f * HOP_LENGTH;
        std::fill(real.begin(), real.end(), 0.0f);
        std::fill(imag.begin(), imag.end(), 0.0f);

        for (int i = 0; i < WIN_LENGTH; ++i) {
            real[i] = samples[offset + i] * hannWindow[i];
        }

        fftRadix2(real, imag);

        for (int k = 0; k < nFreqs; ++k) {
            power[k] = real[k] * real[k] + imag[k] * imag[k];
        }

        for (int m = 0; m < N_MELS; ++m) {
            float melEnergy = dotProduct(melFilters[m].data(), power.data(), nFreqs);
            float logVal = std::log10(std::max(melEnergy, 1e-10f));
            output[m * numFrames + f] = logVal;
            if (logVal > maxLogVal) maxLogVal = logVal;
        }
    }

    // Whisper-style dynamic range clamping & normalization
    float floorVal = maxLogVal - 8.0f;
    for (float& v : output) {
        v = std::max(v, floorVal);
        v = (v + 4.0f) / 4.0f;
    }

    env->ReleaseFloatArrayElements(pcmSamples, samples, JNI_ABORT);

    jfloatArray result = env->NewFloatArray(static_cast<jsize>(output.size()));
    if (result) {
        env->SetFloatArrayRegion(result, 0, static_cast<jsize>(output.size()), output.data());
    }
    return result;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_yemot_offlinemusic_engine_NativeFeatureExtractor_computeFrameEnergyNative(
    JNIEnv* env,
    jobject /* this */,
    jfloatArray pcmSamples,
    jint frameSize
) {
    jsize numSamples = env->GetArrayLength(pcmSamples);
    if (numSamples < frameSize || frameSize <= 0) {
        return env->NewFloatArray(0);
    }
    jfloat* samples = env->GetFloatArrayElements(pcmSamples, nullptr);
    int numFrames = numSamples / frameSize;
    std::vector<float> rms(numFrames, 0.0f);

    for (int f = 0; f < numFrames; ++f) {
        const float* ptr = samples + f * frameSize;
        float energy = dotProduct(ptr, ptr, frameSize);
        rms[f] = std::sqrt(energy / static_cast<float>(frameSize));
    }

    env->ReleaseFloatArrayElements(pcmSamples, samples, JNI_ABORT);
    jfloatArray result = env->NewFloatArray(numFrames);
    if (result) {
        env->SetFloatArrayRegion(result, 0, numFrames, rms.data());
    }
    return result;
}
