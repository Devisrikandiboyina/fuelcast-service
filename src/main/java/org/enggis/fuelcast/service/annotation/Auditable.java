package org.enggis.fuelcast.service.annotation;

import org.enggis.fuelcast.service.enums.ModuleNames;
import org.enggis.fuelcast.service.enums.OperationType;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {

    ModuleNames module();

    OperationType operation();
}

