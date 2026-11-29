#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>
#include <stdint.h>
#include <string.h>

static const char* SERVICE="8e77d501-2b18-49de-91e8-8499f88d0001";
static const char* MEASUREMENT="8e77d501-2b18-49de-91e8-8499f88d0002";
static const int ADC_PIN=34; // Classic ESP32; adapt for other boards.
BLECharacteristic* measurement;
uint32_t sequence=0;
class ServerCallbacks:public BLEServerCallbacks {
  void onDisconnect(BLEServer* server) override { server->startAdvertising(); }
};
void setup(){
  BLEDevice::init("PocketLab ESP32");
  BLEServer* server=BLEDevice::createServer();
  server->setCallbacks(new ServerCallbacks());
  BLEService* service=server->createService(SERVICE);
  measurement=service->createCharacteristic(MEASUREMENT,BLECharacteristic::PROPERTY_NOTIFY);
  measurement->addDescriptor(new BLE2902());
  service->start();
  BLEAdvertising* advertising=BLEDevice::getAdvertising();
  advertising->addServiceUUID(SERVICE);
  advertising->start();
}
void loop(){
  float value=(float)analogRead(ADC_PIN);
  uint8_t packet[8];
  uint32_t bits; memcpy(&bits,&value,4);
  for(int i=0;i<4;i++){packet[i]=(uint8_t)(sequence>>(8*i));packet[4+i]=(uint8_t)(bits>>(8*i));}
  measurement->setValue(packet,8);
  measurement->notify();
  sequence++;
  delay(100);
}
