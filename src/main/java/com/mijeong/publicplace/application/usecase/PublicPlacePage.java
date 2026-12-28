package com.mijeong.publicplace.application.usecase;

import java.util.List;

public record PublicPlacePage(List<PublicPlaceView> items, boolean hasNext) {
}
