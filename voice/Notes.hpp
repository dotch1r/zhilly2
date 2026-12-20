#pragma once
#include <algorithm>
#include <cctype>
#include <cstring>
#include <cstdio>
#include <dirent.h>
#include <sys/stat.h>
#include <string>
#include <vector>

namespace nv {
using std::string;
using std::vector;
inline string ascii(string s) {
    const char* tr[]={"Ç","ç","Ğ","ğ","İ","ı","Ö","ö","Ş","ş","Ü","ü","Â","â","Î","î","Û","û"};
    int i=0;
    for(auto c:tr){
        for(size_t p=0;(p=s.find(c,p))!=string::npos;++p)
            s.replace(p,2,1,"CcGgIiOoSsUuAaIiUu"[i]);
        ++i;
    }
    string t;
    for(unsigned char c:s) {
        if(c>=32 && c<127) t+=char(std::toupper(c));
        else if(c=='\n'||c=='\t') t+=' ';
        else if(c>=192) t+='?';
    }
    return t;
}
inline string key(const string& s){
    string out;
    for(auto c:ascii(s)) if(std::isalnum(c)) out+=c;
    return out;
}
inline int score(const string& q,const string& name){
    if(q.empty()) return 1;
    if(q==name) return 100;
    if(q.size()>=2 && name.find(q)!=string::npos) return 78;
    int n=q.size(),m=name.size();
    if(std::min(n,m)<4 || std::abs(n-m)*4>std::max(n,m)) return 0;
    vector<int> d(n+1);
    for(int j=0;j<=n;j++) d[j]=j;
    for(int i=1;i<=m;i++){
        int prev=d[0]; d[0]=i;
        for(int j=1;j<=n;j++){
            int old=d[j];
            d[j]=std::min({old+1,d[j-1]+1,prev+(q[j-1]!=name[i-1])});
            prev=old;
        }
    }
    return 100-100*d[n]/std::max(n,m);
}
struct Hit {string path; int quality;};
struct Notes {
    vector<Hit> hits;
    bool partial=false;
    template<class Tick> void scan(const string& root,string query,Tick tick){
        hits.clear(); partial=false;
        auto dot=query.rfind('.');
        if(dot!=string::npos && (key(query.substr(dot+1))=="TXT"||key(query.substr(dot+1))=="MD")) query.resize(dot);
        string q=key(query);
        if(!query.empty() && q.empty()) return;
        vector<string> todo{root};
        unsigned count=0;
        while(!todo.empty()){
            auto dir=todo.back();todo.pop_back();
            DIR* d=opendir(dir.c_str());
            if(!d){partial=true;continue;}
            while(auto* ent=readdir(d)){
                if(++count>5000 || (count%12==0 && !tick())){closedir(d);partial=true;return;}
                string file=ent->d_name;
                if(file.empty()||file[0]=='.') continue;
                auto path=dir+"/"+file;
                if(path.size()>480){partial=true;continue;}
                struct stat st{};
                if(stat(path.c_str(),&st)){partial=true;continue;}
                if(S_ISDIR(st.st_mode)){
                    if(todo.size()<128) todo.push_back(path);
                    else partial=true;
                    continue;
                }
                size_t sep=file.rfind('.');
                if(!S_ISREG(st.st_mode)||sep==string::npos) continue;
                auto ext=ascii(file.substr(sep+1));
                if(ext!="TXT" && ext!="MD") continue;
                int rank=score(q,key(file.substr(0,sep)));
                if(!q.empty() && rank<75) continue;
                hits.push_back({path,rank});
                std::sort(hits.begin(),hits.end(),[](const Hit& a,const Hit& b){
                    return a.quality==b.quality?a.path<b.path:a.quality>b.quality;
                });
                if(hits.size()>64){partial=true;hits.pop_back();}
            }
            closedir(d);
        }
    }
    bool unique() const {
        return !partial && !hits.empty() && hits[0].quality>=85 &&
            (hits.size()==1||hits[0].quality-hits[1].quality>=12);
    }
    string preview(size_t i) const {
        if(i>=hits.size())return "Dosya bulunamadi";
        FILE* f=fopen(hits[i].path.c_str(),"rb");
        if(!f) return "Dosya acilamadi";
        string buf(4096,' ');
        auto len=fread(buf.data(),1,buf.size(),f);
        bool ok=!ferror(f); fclose(f); buf.resize(len);
        if(!ok || buf.find('\0')!=string::npos) return "Metin okunamadi";
        if(buf.empty())return "Dosya bos";
        return ascii(buf);
    }
};
}
