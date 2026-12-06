package com.github.b1gsal.carsharingservice.mapper;

import com.github.b1gsal.carsharingservice.config.MapperConfig;
import com.github.b1gsal.carsharingservice.dto.car.CarRequestDto;
import com.github.b1gsal.carsharingservice.dto.car.CarResponseDto;
import com.github.b1gsal.carsharingservice.dto.car.CarUpdateDto;
import com.github.b1gsal.carsharingservice.model.Car;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(config = MapperConfig.class)
public interface CarMapper {
    String IMAGE_PATH = "/images/";

    @Mapping(target = "imageUrl", source = "imageFile", qualifiedByName = "toImageUrl")
    CarResponseDto toDto(Car car);

    @Named("toImageUrl")
    default String toImageUrl(String imageFile) {
        return imageFile == null ? null : IMAGE_PATH + imageFile;
    }

    @Mapping(target = "imageFile", ignore = true)
    Car toModel(CarRequestDto requestDto);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "imageFile", ignore = true)
    void updateCarFromDto(@MappingTarget Car car, CarUpdateDto requestDto);
}
