#pragma once
#include "llama.h"
#include <algorithm>

// How the next token is picked. temperature 0: greedy (the same question gives the same answer).
// A05.44, drawings: above 0 keeps the 40 likeliest tokens (and those at least 5% as likely as the best),
// then picks one at random at that temperature (capped at 1.5), so "Vẽ lại" gives another picture.
inline llama_sampler *axt_make_sampler(float temperature) {
    if (!(temperature > 0.0f)) return llama_sampler_init_greedy();
    llama_sampler *chain = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (!chain) return nullptr;
    llama_sampler_chain_add(chain, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(chain, llama_sampler_init_min_p(0.05f, 1));
    llama_sampler_chain_add(chain, llama_sampler_init_temp(std::min(temperature, 1.5f)));
    llama_sampler_chain_add(chain, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    return chain;
}
