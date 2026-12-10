package com.mindspark.media.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import com.mindspark.media.dto.RoomAccessResponse;

@FeignClient(name = "mindspark-backend")
public interface BackendRoomFeignClient {

    @GetMapping("/internal/rooms/{roomId}/access/{callerSub}")
    RoomAccessResponse fetchRoomAccess(
            @PathVariable("roomId") String roomId,
            @PathVariable("callerSub") String callerSub,
            @RequestHeader("X-Internal-Service-Key") String internalSecret
    );
}
