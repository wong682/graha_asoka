import 'server-only';
import {createServerSupabaseClient} from './supabase';
import {getPublicSettings} from './public-data';
import {getWibDateString,getWibHourNow,addDaysToWibDate,wibDateHourToIsoUtc,getCancelEligibility} from '@/lib/domain/rules';
import {isCalendarDate} from '@/lib/domain/intervals';
import type {Booking,SanitizedScheduleSlot} from '@/types/contracts';
export class BookingError extends Error { constructor(message:string, public status=400){super(message);} }
export async function schedule(date:string){
 const now=new Date(), today=getWibDateString(now), max=addDaysToWibDate(today,20);
 if(!isCalendarDate(date)||date<today||date>max) throw new BookingError('Tanggal tidak valid.');
 const db=createServerSupabaseClient();
 const [base,a,r]=await Promise.all([getPublicSettings(),db.rpc('get_booking_availability',{p_date:date}),db.from('reservations').select('court_id,start_at,end_at,reservation_type,booking_id,bookings(status,start_at)').eq('is_active',true).lt('start_at',wibDateHourToIsoUtc(date,24)).gt('end_at',wibDateHourToIsoUtc(date,0))]);
 if(a.error||r.error) throw new Error('Schedule unavailable');
 const slots:SanitizedScheduleSlot[]=[];
 const rows=(a.data??[]) as {court_id:string;slot_start:string;slot_end:string;available:boolean}[];
 for(const x of rows){
 const h=getWibHourNow(new Date(x.slot_start));
 const hits=(r.data??[]).filter(y=>y.court_id===x.court_id&&Date.parse(y.start_at)<Date.parse(x.slot_end)&&Date.parse(y.end_at)>Date.parse(x.slot_start));
 const block=hits.some(y=>y.reservation_type==='BLOCK');
 const statuses=hits.map(y=>{const b=Array.isArray(y.bookings)?y.bookings[0]:y.bookings;return b?.status==='PENDING'&&Date.parse(b.start_at)<=now.getTime()?null:b?.status;});
 const status=block?'MAINTENANCE':statuses.includes('PLAYING')?'SEDANG_DIPAKAI':statuses.some(Boolean)||(!x.available&&Date.parse(x.slot_start)>now.getTime())?'DIPESAN':null;
 if(status) slots.push({court_id:x.court_id,start_hour:h,end_hour:h+1,status,label:status==='MAINTENANCE'?'Nonaktif':status==='SEDANG_DIPAKAI'?'Sedang Dipakai':'Dipesan'});
 }
 return {rows,publicData:{date_wib:date,today_wib:today,max_date_wib:max,current_hour_wib:date===today?getWibHourNow(now):-1,open_hour:base.settings.open_hour,close_hour:base.settings.close_hour,hourly_rate:base.settings.hourly_rate,minimum_booking_charge:base.settings.minimum_booking_charge,courts:base.courts,slots}};
}
export async function quote(x:{court_id:string;date_wib:string;start_hour:number;duration_hours:number}){
 const {rows,publicData:s}=await schedule(x.date_wib);let max=0;
 for(let h=x.start_hour;h<s.close_hour;h++){if(!rows.some(r=>r.court_id===x.court_id&&getWibHourNow(new Date(r.slot_start))===h&&r.available))break;max++;}
 if(x.duration_hours>max)throw new BookingError('Slot tidak tersedia atau durasi melebihi jadwal.',409);
 if(s.minimum_booking_charge!==20000)throw new Error('Minimum charge mismatch');
 return {...x,end_hour:x.start_hour+x.duration_hours,hourly_rate:s.hourly_rate,minimum_booking_charge:20000,total_amount:Math.max(20000,x.duration_hours*s.hourly_rate),max_available_duration:max};
}
type Row={id:string;booking_code:string;source:Booking['source'];court_id:string;start_at:string;end_at:string;hourly_rate:number;total_amount:number;status:string;rejection_reason:string|null;cancellation_reason:string|null;created_at:string;updated_at:string};
export function mapBooking(b:Row,session:string,name:string,phone:string,play?:{actual_start_at:string;actual_end_at:string|null},payment?:{status:string;paid_at:string|null}){
 const start=new Date(b.start_at),end=new Date(b.end_at),duration=(+end-+start)/3600000;
 const status=b.status==='PENDING'?(+start<=Date.now()?'EXPIRED':'PENDING_APPROVAL'):['PLAYING','COMPLETED'].includes(b.status)?'APPROVED':b.status;
 const booking:Booking={id:b.id,public_ref:b.booking_code,source:b.source,court_id:b.court_id,date_wib:getWibDateString(start),start_hour:getWibHourNow(start),end_hour:getWibHourNow(start)+duration,duration_hours:duration,start_at:b.start_at,end_at:b.end_at,customer_name:name,whatsapp_normalized:phone,guest_session_id:session,hourly_rate_snapshot:b.hourly_rate,minimum_charge_snapshot:20000,total_amount:Number(b.total_amount),reservation_status:status as Booking['reservation_status'],session_status:play?.actual_end_at||b.status==='COMPLETED'?'ENDED':play?.actual_start_at||b.status==='PLAYING'?'ACTIVE':'NOT_STARTED',payment_status:payment?.status==='PAID'?'PAID':'UNPAID',actual_start_at:play?.actual_start_at??null,actual_end_at:play?.actual_end_at??null,rejection_reason:b.rejection_reason,cancel_reason:b.cancellation_reason,payment_confirmed_at:payment?.paid_at??null,nota_id:null,late_note:null,created_at:b.created_at,updated_at:b.updated_at};
 return {...booking,cancel_eligibility:getCancelEligibility(booking)};
}
