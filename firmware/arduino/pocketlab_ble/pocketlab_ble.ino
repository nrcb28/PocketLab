#include <ArduinoBLE.h>
#include <stdint.h>
#include <string.h>

BLEService service("8e77d501-2b18-49de-91e8-8499f88d0001");
BLECharacteristic measurement("8e77d501-2b18-49de-91e8-8499f88d0002", BLENotify, 8, true);
uint32_t sequence=0;
unsigned long last=0;
void setup(){
  if(!BLE.begin()){while(true){delay(1000);}}
  BLE.setLocalName("PocketLab Arduino");
  BLE.setAdvertisedService(service);
  service.addCharacteristic(measurement);
  BLE.addService(service);
  BLE.advertise();
}
void loop(){
  BLE.poll();
  if(!BLE.connected()||millis()-last<100)return;
  last=millis();
  float value=(float)analogRead(A0);
  uint32_t bits; memcpy(&bits,&value,4);
  uint8_t packet[8];
  for(int i=0;i<4;i++){packet[i]=(uint8_t)(sequence>>(8*i));packet[4+i]=(uint8_t)(bits>>(8*i));}
  measurement.writeValue(packet,8);
  sequence++;
}
