import {NextRequest,NextResponse} from 'next/server';
import {quote,BookingError} from '@/lib/server/booking-data';
import {quoteBookingSchema} from '@/lib/validation/schemas';
export async function POST(req:NextRequest){try{const x=quoteBookingSchema.safeParse(await req.json());if(!x.success)return NextResponse.json({error:'Input tidak valid.'},{status:400});return NextResponse.json(await quote(x.data));}catch(e){return NextResponse.json({error:e instanceof BookingError?e.message:'Gagal menghitung tarif.'},{status:e instanceof BookingError?e.status:500});}}
