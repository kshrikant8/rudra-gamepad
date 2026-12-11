#include "BluetoothSerial.h"

BluetoothSerial SerialBT;

// DRIVER 1 - MOTOR A
#define A_RPWM 25
#define A_LPWM 26
#define A_REN  27
#define A_LEN  14

// DRIVER 2 - MOTOR B
#define B_RPWM 32
#define B_LPWM 33
#define B_REN  18
#define B_LEN  19

// DRIVER 3 - STEERING MOTOR
#define C_RPWM 21
#define C_LPWM 22
#define C_REN  23
#define C_LEN  13

int speedValue = 100;
const int steeringSpeed = 65;
const unsigned long steeringMaxTime = 1500;

unsigned long steeringStart = 0;
bool steeringActive = false;
int steeringDirection = 0;

// Drive watchdog: held drive commands must be refreshed by the app.
unsigned long lastDriveCommandAt = 0;
bool driveActive = false;
const unsigned long driveTimeoutMs = 500;

void motorA(int direction, int speed) {
  if (direction == 1) {
    analogWrite(A_RPWM, speed); analogWrite(A_LPWM, 0);
  } else if (direction == -1) {
    analogWrite(A_RPWM, 0); analogWrite(A_LPWM, speed);
  } else {
    analogWrite(A_RPWM, 0); analogWrite(A_LPWM, 0);
  }
}

void motorB(int direction, int speed) {
  direction = -direction; // Original wiring/direction inversion retained.
  if (direction == 1) {
    analogWrite(B_RPWM, speed); analogWrite(B_LPWM, 0);
  } else if (direction == -1) {
    analogWrite(B_RPWM, 0); analogWrite(B_LPWM, speed);
  } else {
    analogWrite(B_RPWM, 0); analogWrite(B_LPWM, 0);
  }
}

void steeringMotor(int direction) {
  if (direction == 1) {
    analogWrite(C_RPWM, steeringSpeed); analogWrite(C_LPWM, 0);
  } else if (direction == -1) {
    analogWrite(C_RPWM, 0); analogWrite(C_LPWM, steeringSpeed);
  } else {
    analogWrite(C_RPWM, 0); analogWrite(C_LPWM, 0);
  }
}

void drive(int A, int B) {
  motorA(A, speedValue);
  motorB(B, speedValue);
  driveActive = (A != 0 || B != 0);
  if (driveActive) lastDriveCommandAt = millis();
}

void stopDrive() {
  motorA(0, speedValue);
  motorB(0, speedValue);
  driveActive = false;
}

void stopSteering() {
  steeringMotor(0);
  steeringActive = false;
  steeringDirection = 0;
}

void stopAll() {
  stopDrive();
  stopSteering();
}

void startSteering(int direction) {
  steeringDirection = direction;
  steeringStart = millis();
  steeringActive = true;
  steeringMotor(direction);
}

void setup() {
  Serial.begin(115200);

  pinMode(A_RPWM, OUTPUT); pinMode(A_LPWM, OUTPUT);
  pinMode(A_REN, OUTPUT);  pinMode(A_LEN, OUTPUT);
  pinMode(B_RPWM, OUTPUT); pinMode(B_LPWM, OUTPUT);
  pinMode(B_REN, OUTPUT);  pinMode(B_LEN, OUTPUT);
  pinMode(C_RPWM, OUTPUT); pinMode(C_LPWM, OUTPUT);
  pinMode(C_REN, OUTPUT);  pinMode(C_LEN, OUTPUT);

  stopAll();

  digitalWrite(A_REN, HIGH); digitalWrite(A_LEN, HIGH);
  digitalWrite(B_REN, HIGH); digitalWrite(B_LEN, HIGH);
  digitalWrite(C_REN, HIGH); digitalWrite(C_LEN, HIGH);

  SerialBT.begin("ESP32_DUAL_MOTOR");
  Serial.println("RUDRA Bluetooth Gamepad Ready");
}

void loop() {
  while (SerialBT.available()) {
    char cmd = SerialBT.read();

    switch (cmd) {
      case 'F': case 'f': drive(1, 1); break;
      case 'B': case 'b': drive(-1, -1); break;
      case 'L': case 'l': drive(-1, 1); break; // Differential pivot left
      case 'R': case 'r': drive(1, -1); break; // Differential pivot right
      case 'Q': case 'q': startSteering(1); break;
      case 'E': case 'e': startSteering(-1); break;
      case 'T': case 't': stopSteering(); break; // Added: stop steering only
      case 'Z': case 'z': stopDrive(); break;    // Added: stop drive only
      case 'S': case 's': case '0': stopAll(); break;
      case '+': speedValue += 10; if (speedValue > 150) speedValue = 150; break;
      case '-': speedValue -= 10; if (speedValue < 50) speedValue = 50; break;
    }

    SerialBT.print("Speed:");
    SerialBT.println(speedValue);
  }

  // Safety timeouts: app refreshes held commands about every 180 ms.
  // If Bluetooth drops or the app closes unexpectedly, motors stop automatically.
  if (driveActive && millis() - lastDriveCommandAt >= driveTimeoutMs) {
    stopDrive();
  }
  if (steeringActive && millis() - steeringStart >= steeringMaxTime) {
    stopSteering();
  }
}
