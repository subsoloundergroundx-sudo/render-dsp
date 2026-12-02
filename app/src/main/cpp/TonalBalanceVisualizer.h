#pragma once

#include <vector>
#include <string>
#include <cmath>
#include <algorithm>
#include <mutex>

// Estruturas de Dados
struct BandTarget {
    float freqCenter;
    float lowerLimitdB;
    float upperLimitdB;
};

class TonalBalanceVisualizer {
private:
    int numBins = 64;
    float sampleRate = 48000.0f;
    
    // Vetores para o espectro
    std::vector<float> currentSpectrumdB; // Espectro instantâneo da música
    std::vector<float> smoothedSpectrumdB;// Espectro com inércia (estilo iZotope)
    std::vector<float> targetLowerdB;     // Limite inferior do Target selecionado
    std::vector<float> targetUpperdB;     // Limite superior do Target selecionado
    
    // Coeficiente de suavização (Smoothing Factor / Inércia)
    // Valores entre 0.85 e 0.95 deixam o gráfico mais "pesado" e estável
    float smoothingAlpha = 0.90f; 

    std::string currentProfile_ = "Master";
    mutable std::mutex dataMutex_;

public:
    TonalBalanceVisualizer(int bins = 64, float sr = 48000.0f) {
        initialize(bins, sr);
    }

    void initialize(int bins, float sr) {
        std::lock_guard<std::mutex> lock(dataMutex_);
        numBins = (bins > 0) ? bins : 64;
        sampleRate = (sr > 0.0f) ? sr : 48000.0f;
        currentSpectrumdB.assign(numBins, -120.0f);
        smoothedSpectrumdB.assign(numBins, -120.0f);
        targetLowerdB.assign(numBins, -22.0f);
        targetUpperdB.assign(numBins, -14.0f);
        loadProfileTargets(currentProfile_);
    }

    void setSmoothingAlpha(float alpha) {
        std::lock_guard<std::mutex> lock(dataMutex_);
        smoothingAlpha = std::clamp(alpha, 0.50f, 0.99f);
    }

    float getSmoothingAlpha() const {
        return smoothingAlpha;
    }

    int getNumBins() const {
        return numBins;
    }

    // Chamado a cada bloco de áudio processado pelo NDK
    void processAudioFrame(const float* fftMagnitudes, bool isEqParameterChanging = false, float eqBandDeltaGain = 0.0f) {
        if (!fftMagnitudes) return;
        std::lock_guard<std::mutex> lock(dataMutex_);

        for (int i = 0; i < numBins; ++i) {
            // 1. Converte magnitude FFT para dB
            float magdB = 20.0f * std::log10(std::max(fftMagnitudes[i], 1e-6f));
            
            // Se o usuário estiver mexendo num parâmetro (ex: EQ), podemos dar 
            // um peso menor à inércia temporariamente ou aplicar a diferença imediata
            if (isEqParameterChanging) {
                // Aplica a alteração do EQ diretamente na faixa correspondente
                magdB += eqBandDeltaGain; 
            }

            currentSpectrumdB[i] = magdB;

            // 2. Aplica o filtro de inércia (EMA) para suavizar o movimento
            // Mantém grande parte do frame anterior, gerando o efeito "estático/suave"
            float alpha = isEqParameterChanging ? (smoothingAlpha * 0.5f) : smoothingAlpha;
            smoothedSpectrumdB[i] = (alpha * smoothedSpectrumdB[i]) + 
                                    ((1.0f - alpha) * currentSpectrumdB[i]);
        }
    }

    // Renderização gráfica e captura de estado para a UI
    void getVisualizerData(float* outSmoothed, float* outTargetLower, float* outTargetUpper, uint8_t* outOutOfTarget, int maxBins) const {
        std::lock_guard<std::mutex> lock(dataMutex_);
        int count = std::min(numBins, maxBins);
        for (int i = 0; i < count; ++i) {
            float val = smoothedSpectrumdB[i];
            float lower = targetLowerdB[i];
            float upper = targetUpperdB[i];

            if (outSmoothed) outSmoothed[i] = val;
            if (outTargetLower) outTargetLower[i] = lower;
            if (outTargetUpper) outTargetUpper[i] = upper;

            // 3. Verificação de desvio do Target (para alerta visual de cor)
            bool isOutOfTarget = (val < lower) || (val > upper);
            if (outOutOfTarget) outOutOfTarget[i] = isOutOfTarget ? 1 : 0;
        }
    }
    
    // Permite alterar o preset de target (ex: EDM, Hip-Hop, Master, Pop, Rock)
    void setTargetProfile(const std::string& profileName) {
        std::lock_guard<std::mutex> lock(dataMutex_);
        currentProfile_ = profileName;
        loadProfileTargets(currentProfile_);
    }

    std::string getTargetProfile() const {
        std::lock_guard<std::mutex> lock(dataMutex_);
        return currentProfile_;
    }

private:
    void loadProfileTargets(const std::string& profileName) {
        // Gera curvas de referência balanceadas (graves a agudos) para os 64 bins logarítmicos
        for (int i = 0; i < numBins; ++i) {
            float norm = static_cast<float>(i) / static_cast<float>(numBins - 1);
            // Centro espectral com leve inclinação natural (pink noise reference)
            float baseCenterDb = -18.0f - (norm * 6.0f);
            float baseTol = 3.5f;

            if (profileName == "EDM") {
                // Sub e Bass reforçados, agudos arejados
                if (norm < 0.25f) baseCenterDb += 4.0f;
                else if (norm > 0.70f) baseCenterDb += 1.5f;
                baseTol = 3.2f;
            } else if (profileName == "Hip-Hop" || profileName == "Trap") {
                // Graves e subgraves expressivos, médios limpos
                if (norm < 0.30f) baseCenterDb += 5.5f;
                else if (norm >= 0.30f && norm <= 0.65f) baseCenterDb -= 1.0f;
                baseTol = 3.5f;
            } else if (profileName == "Pop") {
                // Vocais e presença equilibrados
                if (norm < 0.25f) baseCenterDb += 2.0f;
                else if (norm >= 0.35f && norm <= 0.70f) baseCenterDb += 1.5f;
                baseTol = 3.0f;
            } else if (profileName == "Rock") {
                // Médios com corpo e transientes claros
                if (norm < 0.25f) baseCenterDb += 2.5f;
                else if (norm >= 0.25f && norm <= 0.60f) baseCenterDb += 2.0f;
                baseTol = 3.5f;
            } else {
                // Master / Universal: referência padrão estúdio
                baseTol = 3.5f;
            }

            targetLowerdB[i] = baseCenterDb - baseTol;
            targetUpperdB[i] = baseCenterDb + baseTol;
        }
    }
};
