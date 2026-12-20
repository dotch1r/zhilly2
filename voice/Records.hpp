#pragma once
#include "Notes.hpp"
#include <cstdint>

namespace nv {
using Bytes=vector<uint8_t>;
// Only small NFC Forum Type 2 NDEF text records, never access credentials.
inline Bytes textRecord(const string& text) {
    if(text.empty() || text.size()>96) return {};
    Bytes b={3,uint8_t(7+text.size()),0xd1,1,uint8_t(3+text.size()),'T',2,'t','r'};
    b.insert(b.end(),text.begin(),text.end());
    b.push_back(0xfe);
    while(b.size()%4) b.push_back(0);
    return b;
}
inline bool emptyTag(const Bytes& b){
    if(b.size()<4)return false;
    size_t i=0;
    if(b[0]==3 && b[1]==0)i=2;
    if(b[i]==0xfe)++i;
    for(;i<b.size();++i)if(b[i])return false;
    return true;
}
inline string readRecord(const Bytes& b) {
    if(emptyTag(b)) return "Etiket bos";
    for(size_t i=0;i<b.size();) {
        auto t=b[i++];
        if(t==0)continue;
        if(t==0xfe||i>=b.size())break;
        size_t n=b[i++];
        if(n==255 || i+n>b.size())break;
        if(t!=3){i+=n;continue;}
        if(n<5 || b[i]!=0xd1 || b[i+1]!=1 || b[i+3]!='T' ||
           b[i+2]+4u!=n || (b[i+4]&0x80)) break;
        size_t off=5+(b[i+4]&63);
        if(off>=n) break;
        return string(b.begin()+i+off,b.begin()+i+n);
    }
    return "NDEF metin bulunamadi";
}
inline bool nearPulse(int t,int nominal){return t>nominal*65/100 && t<nominal*135/100;}
inline string decodeNec(const vector<int>& pulses){
    for(size_t i=0;i+66<=pulses.size();++i){
        if(!nearPulse(pulses[i],9000)||!nearPulse(pulses[i+1],4500))continue;
        uint32_t raw=0;
        for(int k=0;k<32;++k){
            if(!nearPulse(pulses[i+2+2*k],560))return {};
            int gap=pulses[i+3+2*k];
            if(nearPulse(gap,1690))raw|=1u<<k;
            else if(!nearPulse(gap,560))return {};
        }
        unsigned addr=raw&0xffffu,cmd=(raw>>16)&255u;
        if((cmd^(raw>>24))!=255u)return {};
        if(((addr&255u)^(addr>>8))==255u)addr&=255u;
        char s[60];snprintf(s,sizeof s,"NEC  ADRES %04X  TUS %02X",addr,cmd);
        return s;
    }
    return {};
}
}
