using System.Net;
using System.Net.Sockets;
using System.Net.NetworkInformation;
using Microsoft.Xna.Framework;

public partial class FactoryGame
{
    const int Port=39761;
    UdpClient link;
    IPEndPoint peer;
    string address="",mine="",netMessage="";
    bool connected;
    float silence,sendIn;
    int packet,lastPacket;
    void OpenLobby(){
        screen=16;netMessage="";
        try{
            mine=string.Join(" / ",NetworkInterface.GetAllNetworkInterfaces()
                .Where(n=>n.OperationalStatus==OperationalStatus.Up)
                .SelectMany(n=>n.GetIPProperties().UnicastAddresses)
                .Select(a=>a.Address).Where(a=>a.AddressFamily==AddressFamily.InterNetwork&&!IPAddress.IsLoopback(a)).Take(2));
        }catch{mine="";}
    }
    void Lobby(){
        Text("ЛОКАЛЬНАЯ СЕТЬ / 1 НА 1",560,99,Gold,21);
        Text("МОЙ IP  "+mine,560,153,Mint,15);
        Text("ВЫБЕРИ СВОЮ МАШИНУ",280,235,Color.White,16);
        choice[0]%=samples.Count;
        model.Show(this,samples[choice[0]],new(36,260,480,240),.48f,.4f,1.42f);
        Btn(35,502,490,samples[choice[0]].Name+" >",()=>choice[0]++);
        Btn(35,570,490,"СОЗДАТЬ БОЙ",()=>StartNet(true),true,70);
        Text("IP ХОЗЯИНА",833,219,Color.White,16);
        Text(address+"_",833,266,Mint,19);
        string keys="123456789.0<";
        for(int i=0;i<keys.Length;i++){
            char key=keys[i];
            Btn(581+i%3*168,300+i/3*65,166,key.ToString(),()=>{
                if(key=='<'){if(address.Length>0)address=address[..^1];}
                else if(address.Length<15)address+=key;
            });
        }
        Btn(581,570,504,"ПОДКЛЮЧИТЬСЯ",()=>StartNet(false),false,70);
        Btn(35,665,260,"НАЗАД",()=>screen=12);
        Text(netMessage,694,690,Color.Salmon,14);
    }
    void StartNet(bool host){
        peer=null;
        if(!host){
            if(!IPAddress.TryParse(address,out var ip)||ip.AddressFamily!=AddressFamily.InterNetwork||
                ip.ToString()!=address||ip.GetAddressBytes()[0]>=224){netMessage="ПРОВЕРЬ IP";return;}
            peer=new(ip,Port);
        }
        try{
            link=new UdpClient(host?Port:0);
            tanks[host?0:1]=samples[choice[0]%samples.Count];tanks[host?1:0]=samples[0];
            connected=false;silence=sendIn=packet=lastPacket=0;
            netMessage=host?"ЖДУ ИГРОКА":"ПОДКЛЮЧЕНИЕ";
            EnterCity(false,host?0:1);
        }catch(SocketException){netMessage="СЕТЬ НЕДОСТУПНА";}
    }
    byte[] Encode(){
        using var buffer=new MemoryStream();using var w=new BinaryWriter(buffer);
        w.Write(0x46414240);w.Write(++packet);w.Write(local);w.Write(samples.IndexOf(tanks[local]));
        if(local==1){
            var c=cmd[1];w.Write(c.Gas);w.Write(c.Steer);w.Write(c.Aim);w.Write(c.Ammo);w.Write(c.Fire);
        }else{
            w.Write(elapsed);
            foreach(var d in drivers){
                w.Write(d.P.X);w.Write(d.P.Y);w.Write(d.Hull);w.Write(d.Aim);w.Write(d.Aux);
                w.Write(d.Speed);w.Write(d.Reload);w.Write(d.Small);w.Write(d.Flash);w.Write(d.Hurt);w.Write(d.Life);d.Wreck.Write(w);
                w.Write(d.Wreck.Tracks);w.Write(d.LastDamage);w.Write(d.Notice);
                w.Write(d.MissileTime);w.Write(d.Missile.X);w.Write(d.Missile.Y);w.Write(d.Course);
            }
        }
        return buffer.ToArray();
    }
    bool Decode(byte[] data){
        if(data.Length!=(local==0?33:364))return false;
        using var r=new BinaryReader(new MemoryStream(data));
        if(r.ReadInt32()!=0x46414240)return false;
        int seq=r.ReadInt32(),side=r.ReadInt32(),index=r.ReadInt32();
        if(seq<=lastPacket||side!=1-local||index<0||index>=samples.Count)return false;
        for(int j=16;j<data.Length-3;j+=4){
            float v=BitConverter.ToSingle(data,j);
            if(!float.IsFinite(v)||Math.Abs(v)>100000)return false;
        }
        if(lastPacket==0){
            tanks[side]=samples[index];drivers[side]=new(tanks[side],side);
        }
        if(local==0){
            cmd[1]=new(){Gas=Math.Clamp(r.ReadSingle(),-1,1),Steer=Math.Clamp(r.ReadSingle(),-1,1),
                Aim=Diff(r.ReadSingle()),Ammo=Math.Clamp(r.ReadInt32(),0,7),Fire=r.ReadBoolean()};
        }else{
            elapsed=r.ReadSingle();
            foreach(var d in drivers){
                d.P=Vector2.Clamp(new(r.ReadSingle(),r.ReadSingle()),Vector2.One,new Vector2(51));
                d.Hull=Diff(r.ReadSingle());d.Aim=Diff(r.ReadSingle());d.Aux=Diff(r.ReadSingle());
                d.Speed=r.ReadSingle();d.Reload=r.ReadSingle();d.Small=r.ReadSingle();d.Flash=r.ReadSingle();d.Hurt=r.ReadSingle();
                d.Life=Math.Clamp(r.ReadInt32(),0,d.Max);d.Wreck.Read(r);
                d.Wreck.Tracks=r.ReadInt32()&3;d.LastDamage=r.ReadInt32();d.Notice=r.ReadSingle();
                d.MissileTime=r.ReadSingle();d.Missile=new(r.ReadSingle(),r.ReadSingle());d.Course=r.ReadSingle();
            }
        }
        lastPacket=seq;connected=true;silence=0;return true;
    }
    void NetTick(float dt){
        try{
            silence+=dt;sendIn-=dt;
            for(int i=0;i<12&&link.Available>0;i++){
                IPEndPoint sender=new(IPAddress.Any,0);
                var data=link.Receive(ref sender);
                if((peer==null||peer.Equals(sender))&&Decode(data))peer=sender;
            }
            if(silence>4&&lastPacket>0||silence>12&&local==1){connected=false;netMessage="НЕТ СВЯЗИ";}
            if(local==0&&connected){
                if(silence>.4f)cmd[1]=new(){Aim=drivers[1].Aim};
                Simulate(Math.Min(.06f,dt));
            }
            if(peer!=null&&sendIn<=0){
                sendIn=.033f;var bytes=Encode();link.Send(bytes,bytes.Length,peer);
            }
        }catch(SocketException){connected=false;netMessage="НЕТ СВЯЗИ";}
    }
}


